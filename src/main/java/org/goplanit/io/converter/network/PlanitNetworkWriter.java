package org.goplanit.io.converter.network;

import java.math.BigInteger;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.goplanit.io.xml.util.XmlEnumConversionUtil;
import org.goplanit.utils.geo.PlanitCrsUtils;
import org.goplanit.utils.id.IdMapperType;
import org.goplanit.converter.idmapping.NetworkIdMapper;
import org.goplanit.converter.network.NetworkWriter;
import org.goplanit.io.xml.util.PlanitSchema;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.LayeredNetwork;
import org.goplanit.network.layer.macroscopic.MacroscopicNetworkLayerImpl;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.locale.CountryNames;
import org.goplanit.utils.math.Precision;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.misc.StringUtils;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.mode.Modes;
import org.goplanit.utils.mode.PhysicalModeFeatures;
import org.goplanit.utils.mode.UsabilityModeFeatures;
import org.goplanit.utils.network.layer.MacroscopicNetworkLayer;
import org.goplanit.utils.network.layer.macroscopic.*;
import org.goplanit.utils.graph.directed.BannedTurn;
import org.goplanit.utils.graph.directed.BannedTurns;
import org.goplanit.utils.network.layer.macroscopic.intersection.Intersection;
import org.goplanit.utils.network.layer.macroscopic.intersection.IntersectionSegment;
import org.goplanit.utils.network.layer.macroscopic.intersection.IntersectionSignalSegment;
import org.goplanit.utils.network.layer.macroscopic.intersection.Intersections;
import org.goplanit.utils.network.layer.macroscopic.intersection.NonSpatialIntersection;
import org.goplanit.utils.network.layer.macroscopic.intersection.SpatialIntersection;
import org.goplanit.utils.network.layer.macroscopic.tollroad.TollRoads;
import org.goplanit.utils.network.layer.physical.Node;
import org.goplanit.utils.network.layer.physical.Nodes;
import org.goplanit.xml.generated.v2.*;

/**
 * Writer to persist a PLANit network to disk in the native PLANit format. By default the xml ids are used for writing
 * out the ids in the XML.
 * 
 * @author markr
 *
 */
public class PlanitNetworkWriter extends UnTypedPlanitCrsWriterImpl<LayeredNetwork<?,?>> implements NetworkWriter {
 
  /** the logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitNetworkWriter.class.getCanonicalName());

  /**
   * A green ratio or saturation flow factor of an approach or internal segment as written: left out when it is 1, the
   * value it has when left out
   *
   * @param value to write
   * @return the value, null when it is 1 so the attribute is left out
   */
  private static Double nullWhenOne(double value) {
    return value == 1 ? null : value;
  }
                 
  /** XML memory model equivalent of the PLANit memory mode */
  private final XMLElementMacroscopicNetwork xmlRawNetwork;
  
  /** network writer settings to use */
  private final PlanitNetworkWriterSettings settings;
  
  /* track logging prefix for current layer */
  private String currLayerLogPrefix;

  /**
   * Populate the xml /<ban/> element. If the turn is not a ban, log and skip
   *
   * @param xmlTurnBanList to add the banned turn to
   * @param bannedTurn to populate from
   */
  private void populateXmlTurnBan(
      List<org.goplanit.xml.generated.v2.BanType> xmlTurnBanList, final BannedTurn bannedTurn) {
    var xmlTurnBan = new org.goplanit.xml.generated.v2.BanType();

    /* XML id */
    xmlTurnBan.setId(getPrimaryIdMapper().getBannedTurnIdMapper().apply(bannedTurn));

    /* external id */
    if(bannedTurn.hasExternalId()) {
      xmlTurnBan.setExternalid(bannedTurn.getExternalId());
    }

    xmlTurnBan.setFromlsref(getPrimaryIdMapper().getMacroscopicLinkSegmentIdMapper().apply(
        (MacroscopicLinkSegment) bannedTurn.getSegmentFrom()));
    xmlTurnBan.setTolsref(getPrimaryIdMapper().getMacroscopicLinkSegmentIdMapper().apply(
        (MacroscopicLinkSegment) bannedTurn.getSegmentTo()));

    /* modes, only when it does not ban every mode */
    if(bannedTurn instanceof MacroscopicBannedTurn && ((MacroscopicBannedTurn) bannedTurn).hasExplicitlyBannedModes()){
      xmlTurnBan.setModerefs(ModeXmlUtils.getXmlModeReferences(
          ((MacroscopicBannedTurn) bannedTurn).getExplicitlyBannedModes(), getPrimaryIdMapper().getModeIdMapper()));
    }

    /* turn bans */
    xmlTurnBanList.add(xmlTurnBan);
  }

  /** Populate the xml /<turns/> element
   *
   * @param xmlNetworkLayer to populate link segments on
   * @param bannedTurns to populate XML with
   */
  private void populateXmlTurns(XMLElementInfrastructureLayer xmlNetworkLayer, BannedTurns bannedTurns) {
    var xmlTurns = xmlNetworkLayer.getTurns();
    if(bannedTurns.isEmpty()){
      xmlNetworkLayer.setTurns(null);
      return;
    }

    if(xmlTurns == null) {
      xmlTurns = new TurnsType();
      xmlNetworkLayer.setTurns(xmlTurns);
    }

    // jaxb naming issue, should be "bans"
    final var xmlBannedTurns = xmlTurns.getBen();
    bannedTurns.streamSortedBy(getPrimaryIdMapper().getBannedTurnIdMapper()).forEach(turnBan -> {
      populateXmlTurnBan(xmlBannedTurns, turnBan);
    });
  }

  /**
   * Create the xml {@code <approaches>} element of an intersection of either kind. Whether an approach has a signal of
   * its own is written only where it differs from the control type, and its green ratio and saturation flow factor only
   * where they are not 1
   *
   * @param intersection to populate from, its approaches written sorted by their mapped ids
   * @return the element, null when the intersection has no approaches and the element is left out
   */
  private XMLElementIntersectionApproaches createXmlIntersectionApproaches(Intersection intersection) {
    if(intersection.getApproaches().isEmpty()){
      return null;
    }

    var segmentIdMapper = getPrimaryIdMapper().getLinkSegmentIdMapper();
    var xmlApproaches = new XMLElementIntersectionApproaches();
    var sortedApproaches = intersection.getApproaches().stream().sorted(
        Comparator.comparing(IntersectionSegment::getLinkSegment, Comparator.comparing(segmentIdMapper)));
    sortedApproaches.forEach(approach -> {
      var xmlApproach = new XMLElementIntersectionApproach();
      xmlApproach.setRef(segmentIdMapper.apply(approach.getLinkSegment()));
      if(approach.hasSignal() != intersection.isSignalised()){
        xmlApproach.setSignal(approach.hasSignal());
      }
      if(approach instanceof IntersectionSignalSegment){
        xmlApproach.setGreenratio(nullWhenOne(((IntersectionSignalSegment) approach).getGreenRatio()));
      }
      xmlApproach.setSatflowfactor(nullWhenOne(approach.getSaturationFlowFactor()));
      xmlApproaches.getApproaches().add(xmlApproach);
    });
    return xmlApproaches;
  }

  /**
   * Populate the xml {@code <internalsegments>} and {@code <internalsignalsegments>} elements of a spatial
   * intersection, each left out when it would be empty. Each internal segment is written in one of the two, one with a
   * signal with its green ratio and saturation flow factor where they are not 1
   *
   * @param xmlIntersection to add the elements to
   * @param intersection to populate from, its internal segments written sorted by their mapped ids
   */
  private void populateXmlIntersectionInternalSegments(
      XMLElementSpatialIntersection xmlIntersection, SpatialIntersection intersection) {
    var segmentIdMapper = getPrimaryIdMapper().getLinkSegmentIdMapper();
    var plain = intersection.getIntersectionInternalSegments().stream().filter(internal -> !internal.hasSignal())
        .map(IntersectionSegment::getLinkSegment).collect(Collectors.toList());
    var withSignal = intersection.getIntersectionInternalSegments().stream()
        .filter(IntersectionSignalSegment.class::isInstance).map(IntersectionSignalSegment.class::cast)
        .collect(Collectors.toList());
    if(!plain.isEmpty()){
      var xmlInternalSegments = new XMLElementIntersectionInternalSegments();
      xmlInternalSegments.setRefs(StringUtils.toSortedCommaSeparatedString(plain, segmentIdMapper));
      xmlIntersection.setInternalsegments(xmlInternalSegments);
    }
    if(!withSignal.isEmpty()){
      var xmlInternalSignalSegments = new XMLElementIntersectionInternalSignalSegments();
      withSignal.stream().sorted(Comparator.comparing(
          IntersectionSignalSegment::getLinkSegment, Comparator.comparing(segmentIdMapper))).forEach(internal -> {
        var xmlInternalSignalSegment = new XMLElementIntersectionInternalSignalSegment();
        xmlInternalSignalSegment.setRef(segmentIdMapper.apply(internal.getLinkSegment()));
        xmlInternalSignalSegment.setGreenratio(nullWhenOne(internal.getGreenRatio()));
        xmlInternalSignalSegment.setSatflowfactor(nullWhenOne(internal.getSaturationFlowFactor()));
        xmlInternalSignalSegments.getInternalsignalsegments().add(xmlInternalSignalSegment);
      });
      xmlIntersection.setInternalsignalsegments(xmlInternalSignalSegments);
    }
  }

  /**
   * Create the xml {@code <movements>} element for movements, of a spatial intersection or independent ones. Only a
   * ban placed on a movement itself is written: {@code directban} when there is one, with {@code bannedmoderefs} when
   * it does not ban every mode. A green ratio or saturation flow factor is written whenever the movement has one, also
   * when it is 1, since it is used in place of its approach's
   *
   * @param movements to populate from, written sorted by their mapped ids
   * @return the element, null when there are no movements and the element is left out
   */
  private XMLElementMovements createXmlMovements(Collection<SpatialMovement> movements) {
    if(movements.isEmpty()){
      return null;
    }

    var movementIdMapper = getPrimaryIdMapper().getSpatialMovementIdMapper();
    var segmentIdMapper = getPrimaryIdMapper().getLinkSegmentIdMapper();
    var xmlMovements = new XMLElementMovements();
    movements.stream().sorted(Comparator.comparing(movementIdMapper)).forEach(movement -> {
      var xmlMovement = new XMLElementMovement();
      xmlMovement.setId(movementIdMapper.apply(movement));
      if(movement.hasExternalId()){
        xmlMovement.setExternalid(movement.getExternalId());
      }
      xmlMovement.setFromlsref(segmentIdMapper.apply(movement.getLinkSegmentFrom()));
      xmlMovement.setTolsref(segmentIdMapper.apply(movement.getLinkSegmentTo()));
      xmlMovement.setLength(movement.getLengthKm());
      if(movement.hasDirectBan()){
        xmlMovement.setDirectban(true);
        if(!movement.getExplicitlyDirectlyBannedModes().isEmpty()){
          xmlMovement.setBannedmoderefs(ModeXmlUtils.getXmlModeReferences(
              movement.getExplicitlyDirectlyBannedModes(), getPrimaryIdMapper().getModeIdMapper()));
        }
      }
      xmlMovement.setGreenratio(movement.getGreenRatio());
      xmlMovement.setSatflowfactor(movement.getSaturationFlowFactor());
      xmlMovements.getMovements().add(xmlMovement);
    });
    return xmlMovements;
  }

  /**
   * Populate what the xml elements of both kinds of intersection have in their base type: control, kinds and approaches
   *
   * @param xmlIntersection to populate
   * @param intersection to populate from
   */
  private void populateXmlIntersectionBase(
      XMLElementIntersectionBase xmlIntersection,
      final Intersection intersection) {
    xmlIntersection.setControl(XmlEnumConversionUtil.planitToXml(intersection.getControlType()));
    intersection.getTypes().forEach(type -> xmlIntersection.getTypes().add(XmlEnumConversionUtil.planitToXml(type)));
    xmlIntersection.setApproaches(createXmlIntersectionApproaches(intersection));
  }

  /**
   * Populate the xml {@code <intersection>} element of a non-spatial intersection
   *
   * @param xmlIntersectionList to add the intersection to
   * @param intersection to populate from
   */
  private void populateXmlNonSpatialIntersection(
      List<XMLElementIntersection> xmlIntersectionList, final NonSpatialIntersection intersection) {
    var xmlIntersection = new XMLElementIntersection();
    xmlIntersection.setId(getPrimaryIdMapper().getIntersectionIdMapper().apply(intersection));
    if(intersection.hasExternalId()) {
      xmlIntersection.setExternalid(intersection.getExternalId());
    }
    populateXmlIntersectionBase(xmlIntersection, intersection);
    xmlIntersection.setNoderef(getPrimaryIdMapper().getVertexIdMapper().apply(intersection.getNode()));
    xmlIntersectionList.add(xmlIntersection);
  }

  /**
   * Populate the xml {@code <spatialintersection>} element of a spatial intersection
   *
   * @param xmlIntersectionList to add the intersection to
   * @param intersection to populate from
   */
  private void populateXmlSpatialIntersection(
      List<XMLElementSpatialIntersection> xmlIntersectionList, final SpatialIntersection intersection) {
    var xmlIntersection = new XMLElementSpatialIntersection();
    xmlIntersection.setId(getPrimaryIdMapper().getIntersectionIdMapper().apply(intersection));
    if(intersection.hasExternalId()) {
      xmlIntersection.setExternalid(intersection.getExternalId());
    }
    populateXmlIntersectionBase(xmlIntersection, intersection);

    /* member nodes, sorted by their mapped ids, internal segments, movements */
    xmlIntersection.setNoderefs(StringUtils.toSortedCommaSeparatedString(
        intersection.getMemberNodes(), getPrimaryIdMapper().getVertexIdMapper()));
    populateXmlIntersectionInternalSegments(xmlIntersection, intersection);
    xmlIntersection.setMovements(createXmlMovements(intersection.getMovements()));

    xmlIntersectionList.add(xmlIntersection);
  }

  /** Populate the xml {@code <intersections>} element, left out when the layer has no intersections. The non-spatial
   * intersections are written first, then the spatial ones
   *
   * @param xmlNetworkLayer to populate intersections on
   * @param intersections to populate XML with, sorted by their mapped ids
   */
  private void populateXmlIntersections(XMLElementInfrastructureLayer xmlNetworkLayer, Intersections intersections) {
    if(intersections.isEmpty()){
      xmlNetworkLayer.setIntersections(null);
      return;
    }

    var xmlIntersections = new XMLElementIntersections();
    xmlNetworkLayer.setIntersections(xmlIntersections);
    intersections.streamSortedBy(getPrimaryIdMapper().getIntersectionIdMapper()).forEach(intersection -> {
      if(intersection instanceof SpatialIntersection){
        populateXmlSpatialIntersection(xmlIntersections.getSpatialintersections(), (SpatialIntersection) intersection);
      }else{
        populateXmlNonSpatialIntersection(xmlIntersections.getIntersections(), (NonSpatialIntersection) intersection);
      }
    });
  }

  /**
   * Populate the xml {@code <tollroads>} element of a layer: each toll road with its link segments in its own order and
   * the modes that pay as given, named or exempted, so one naming neither is written with neither and keeps paying by
   * default. Left out when the layer has no toll roads
   *
   * @param xmlNetworkLayer to populate on
   * @param tollRoads to populate from, written sorted by their mapped ids
   */
  private void populateXmlTollRoads(XMLElementInfrastructureLayer xmlNetworkLayer, TollRoads tollRoads) {
    if(tollRoads.isEmpty()){
      xmlNetworkLayer.setTollroads(null);
      return;
    }

    var xmlTollRoads = new XMLElementTollRoads();
    xmlNetworkLayer.setTollroads(xmlTollRoads);
    var modeIdMapper = getPrimaryIdMapper().getModeIdMapper();
    tollRoads.streamSortedBy(getPrimaryIdMapper().getTollRoadIdMapper()).forEach(tollRoad -> {
      var xmlTollRoad = new XMLElementTollRoad();
      xmlTollRoad.setId(getPrimaryIdMapper().getTollRoadIdMapper().apply(tollRoad));
      if(tollRoad.hasExternalId()){
        xmlTollRoad.setExternalid(tollRoad.getExternalId());
      }
      xmlTollRoad.setName(tollRoad.getName());
      xmlTollRoad.setLsrefs(StringUtils.toCommaSeparatedString(tollRoad.getLinkSegments(),
          getPrimaryIdMapper().getMacroscopicLinkSegmentIdMapper()));
      var pricedModes = tollRoad.getPricedModeInfo();
      if(!pricedModes.getPricedModes().isEmpty()){
        xmlTollRoad.setPricedmoderefs(ModeXmlUtils.getXmlModeReferences(pricedModes.getPricedModes(), modeIdMapper));
      }
      if(!pricedModes.getExemptedModes().isEmpty()){
        xmlTollRoad.setPricedexemptmoderefs(
            ModeXmlUtils.getXmlModeReferences(pricedModes.getExemptedModes(), modeIdMapper));
      }
      xmlTollRoads.getTollroads().add(xmlTollRoad);
    });
  }

  /** Populate the xml {@code <independentmovements>} element: the spatial movements of the layer that belong to no
   * intersection. Left out when there are none
   *
   * @param xmlNetworkLayer to populate on
   * @param layer to populate from
   */
  private void populateXmlIndependentMovements(
      XMLElementInfrastructureLayer xmlNetworkLayer, MacroscopicNetworkLayer layer) {
    Set<SpatialMovement> ofIntersections = Collections.newSetFromMap(new IdentityHashMap<>());
    layer.getIntersections().streamSpatial()
        .forEach(intersection -> ofIntersections.addAll(intersection.getMovements()));
    var independent = layer.getSpatialMovements().stream()
        .filter(movement -> !ofIntersections.contains(movement)).collect(Collectors.toList());
    xmlNetworkLayer.setIndependentmovements(createXmlMovements(independent));
  }

  /**
   * populate a single xml link segment element based on the passed in PLANit link segment
   * 
   * @param xmlLinkSegment to populate
   * @param linkSegment the PLANit link segment instance to populate from
   */
  private void populateLinkSegment(XMLElementLinkSegment xmlLinkSegment, MacroscopicLinkSegment linkSegment) {
    /* id */
    xmlLinkSegment.setId(getPrimaryIdMapper().getMacroscopicLinkSegmentIdMapper().apply(linkSegment));
    /* max speed */
    xmlLinkSegment.setMaxspeed(linkSegment.getPhysicalSpeedLimitKmH());
    /* number of lanes */
    xmlLinkSegment.setNumberoflanes(BigInteger.valueOf(linkSegment.getNumberOfLanes()));
    if(!linkSegment.hasLinkSegmentType()) {
      LOGGER.severe(String.format("missing link segment type on link segment %s (id:%d)",
              linkSegment.getExternalId(), linkSegment.getId()));
    }else {
      xmlLinkSegment.setTyperef(getPrimaryIdMapper().getLinkSegmentTypeIdMapper().apply(
              linkSegment.getLinkSegmentType()));
    }
  }  
  
  /** populate a link's link segments
   * 
   * @param xmlLink to populate link segments on
   * @param link to populate link segments from
   */
  private void populateLinkSegments(org.goplanit.xml.generated.v2.Link xmlLink, MacroscopicLink link) {
    List<XMLElementLinkSegment> xmlLinkSegments = xmlLink.getLinksegments();
    
    if(link.hasLinkSegmentAb()) {
      link.getLinkSegmentAb().validate();
      XMLElementLinkSegment xmlLinkSegment = new XMLElementLinkSegment();
      /* direction A->B */
      xmlLinkSegment.setDir(Direction.A_B);
      populateLinkSegment(xmlLinkSegment, link.getLinkSegmentAb());
      xmlLinkSegments.add(xmlLinkSegment);
    }
    if(link.hasLinkSegmentBa()) {
      link.getLinkSegmentBa().validate();
      XMLElementLinkSegment xmlLinkSegment = new XMLElementLinkSegment();
      /* direction B->A */
      xmlLinkSegment.setDir(Direction.B_A);
      populateLinkSegment(xmlLinkSegment, link.getLinkSegmentBa());
      xmlLinkSegments.add(xmlLinkSegment);
    }
    
    if(xmlLinkSegments==null && (link.hasLinkSegmentAb() || link.hasLinkSegmentBa())) {
      LOGGER.severe(String.format("link %s (id:%d) has no xm Link segment element, but does have link segments",
              link.getExternalId(), link.getId()));
    }    
  }
  
  /**
   * Populate the xml /<link/> element
   *  
   * @param xmlLinkList to add link to 
   * @param link to populate from
   */
  private void populateXmlLink(List<org.goplanit.xml.generated.v2.Link> xmlLinkList, final MacroscopicLink link) {
    var xmlLink = new org.goplanit.xml.generated.v2.Link();
    
    /* XML id */
    xmlLink.setId(getPrimaryIdMapper().getLinkIdMapper().apply(link));
    
    /* external id */
    if(link.hasExternalId()) {
      xmlLink.setExternalid(link.getExternalId());
    }
    
    /* length - only persist if it differs from the geographic length */
    boolean useOverrideLength = true;
    if(getGeoUtils()!= null && link.hasGeometry()) {
      double geographicLength = getGeoUtils().getDistanceInKilometres(link.getGeometry());
      if(Precision.equal(geographicLength, link.getLengthKm(), Precision.EPSILON_6)) {
        useOverrideLength = false;
      }
    }
    
    if(useOverrideLength) {
      XMLElementLinkLengthType xmlLinkLength = new XMLElementLinkLengthType();
      xmlLinkLength.setUnit(LengthUnit.KM);    
      xmlLinkLength.setValue(link.getLengthKm());
      xmlLink.setLength(xmlLinkLength);
    }
        
    if(link.hasName()) {
      /* name */
      xmlLink.setName(link.getName());      
    }
    /* node A ref */
    xmlLink.setNodearef(getPrimaryIdMapper().getVertexIdMapper().apply(link.getNodeA()));
    /* node B ref */
    xmlLink.setNodebref(getPrimaryIdMapper().getVertexIdMapper().apply(link.getNodeB()));
    
    /* line string */
    if(link.hasGeometry()) {
      xmlLink.setLineString(createGmlLineStringType(link.getGeometry()));
    }

    if(link.hasInputProperty()){
      xmlLink.setCustom(createCustomProperties(link.getInputPropertyKeys(), link::getInputProperty));
    }
        
    /* link segments */
    populateLinkSegments(xmlLink, link);
    
    xmlLinkList.add(xmlLink);
  }
  
  
  /**
   * Populate the xml /<links/> element
   * 
   * @param xmlNetworkLayer to populate on
   * @param links to populate from
   */
  private void populateXmlLinks(final XMLElementInfrastructureLayer xmlNetworkLayer, final MacroscopicLinks links) {
    XMLElementLinks xmlLinks = xmlNetworkLayer.getLinks();
    if(xmlLinks == null) {
      xmlLinks = new XMLElementLinks();
      xmlNetworkLayer.setLinks(xmlLinks);
    }
    
    /* link */
    final var xmlLinkList = xmlLinks.getLinks();
    links.streamSortedBy(getPrimaryIdMapper().getLinkIdMapper()).forEach(link -> {
      link.validate();
      populateXmlLink(xmlLinkList, link);
    });
  } 
  
  /**
   * Create the custom properties element of a link or node from its input properties, each value written as text
   *
   * @param keys of the input properties
   * @param valueByKey the value of each key
   * @return the custom properties element
   */
  private static CustomPropertiesType createCustomProperties(
      Collection<String> keys, Function<String, Object> valueByKey) {
    //todo only supporting string values, no way of enforcing a type (needs to be part of schema)
    var customProperties = new CustomPropertiesType();
    var xmlEntryElements = customProperties.getEntryElements();
    keys.forEach(key -> {
      var xmlEntry = new org.goplanit.xml.generated.v2.EntryElement();
      xmlEntry.setKeyAttribute(key);
      xmlEntry.setValue(valueByKey.apply(key).toString());
      xmlEntryElements.add(xmlEntry);
    });
    return customProperties;
  }

  /**
   *  Populate the xml /<node/> element
   * 
   * @param xmlNodeList to add node to
   * @param node to populate from
   */  
  private void populateXmlNode(final List<org.goplanit.xml.generated.v2.Node> xmlNodeList, final Node node) {
    var xmlNode = new org.goplanit.xml.generated.v2.Node();
    xmlNodeList.add(xmlNode);
    
    /* Xml id */
    xmlNode.setId(getPrimaryIdMapper().getVertexIdMapper().apply(node));
    
    /* external id */
    if(node.hasExternalId()) {
      xmlNode.setExternalid(node.getExternalId());
    }    

    /* name */
    xmlNode.setName(node.getName());

    /* input properties, as for links */
    if(node.hasInputProperty()){
      xmlNode.setCustom(createCustomProperties(node.getInputPropertyKeys(), node::getInputProperty));
    }
    
    /* location */
    if(!node.hasPosition()){
      LOGGER.warning(String.format("Node (%s) without position, unable to create GML point", node.getIdsAsString()));
      return;
    }
    xmlNode.setPoint(createGmlPointType(node.getPosition()));    
  }

  /**
   * Populate the xml /<nodes/> element
   * 
   * @param xmlNetworkLayer to populate on
   * @param nodes to populate from
   */  
  private void populateXmlNodes(final XMLElementInfrastructureLayer xmlNetworkLayer, Nodes nodes) {
    XMLElementNodes xmlNodes = xmlNetworkLayer.getNodes(); 
    if(xmlNodes == null) {
      xmlNodes = new XMLElementNodes();
      xmlNetworkLayer.setNodes(xmlNodes);
    }
        
    /* node */
    final var xmlNodeList = xmlNodes.getNodes();
    nodes.streamSortedBy(getPrimaryIdMapper().getVertexIdMapper()).forEach(
            node -> populateXmlNode(xmlNodeList, node));
  }
  
  /**
   *  Populate the xml link segment type modes' /<mode/> element containing the mode specific properties of 
   *  this link segment type
   *  
   * @param xmlAccess to add mode access to 
   * @param accessGroupProperties to populate from
   */   
  private void populateLinkSegmentTypeAccessGroupProperties(
          Access xmlAccess, AccessGroupProperties accessGroupProperties) {
    var accessGroupList = xmlAccess.getAccessgroups();
    XMLElementAccessGroup xmlAccessGroup = new XMLElementAccessGroup();
    
    /* mode ref id */
    Set<Mode> accessModes = accessGroupProperties.getAccessModes();
    String modeRefs = ModeXmlUtils.getXmlModeReferences(accessModes, getPrimaryIdMapper().getModeIdMapper());
    xmlAccessGroup.setModerefs(modeRefs);
    
    /* critical speed */
    if(accessGroupProperties.isCriticalSpeedKmHSet()) {
      xmlAccessGroup.setCritspeed(accessGroupProperties.getCriticalSpeedKmH());
    }
    
    /* maximum speed */
    if(accessGroupProperties.isMaximumSpeedKmHSet()) {
      xmlAccessGroup.setMaxspeed(accessGroupProperties.getMaximumSpeedKmH());
    }
    
    accessGroupList.add(xmlAccessGroup);
  }  
  
  /**
   *  Populate the xml /<linksegmenttype/> element
   *  
   * @param xmlLinkSegmentTypeList to add link segment type to 
   * @param linkSegmentType to populate from
   */  
  private void populateXmlLinkSegmentType(
          List<XMLElementLinkSegmentType> xmlLinkSegmentTypeList, MacroscopicLinkSegmentType linkSegmentType) {
    XMLElementLinkSegmentType xmlLinkSegmentType = new XMLElementLinkSegmentType();
    
    /* Xml id */
    xmlLinkSegmentType.setId(getPrimaryIdMapper().getLinkSegmentTypeIdMapper().apply(linkSegmentType));
    
    /* external id */
    if(linkSegmentType.hasExternalId()) {
      xmlLinkSegmentType.setExternalid(linkSegmentType.getExternalId());
    }
    
    /* capacity */
    if(linkSegmentType.isExplicitCapacityPerLaneSet()) {
      xmlLinkSegmentType.setCapacitylane(linkSegmentType.getExplicitCapacityPerLane());
    }
    /* max density */
    if(linkSegmentType.isExplicitMaximumDensityPerLaneSet()) {
      xmlLinkSegmentType.setMaxdensitylane(linkSegmentType.getExplicitMaximumDensityPerLane());
    }
    /* name */
    xmlLinkSegmentType.setName(linkSegmentType.getName());
    
    /* mode properties */
    var xmlTypeAccess = xmlLinkSegmentType.getAccess();
    if(xmlTypeAccess == null) {
      xmlTypeAccess = new org.goplanit.xml.generated.v2.Access();
      xmlLinkSegmentType.setAccess(xmlTypeAccess);
    }

    /* only apply once per access properties since it may be referenced by multiple modes */
    Set<Mode> processedModes = new TreeSet<>();
    final var finalXmlTypeAccess = xmlTypeAccess;
    linkSegmentType.getAllowedModes().stream().sorted(Comparator.comparing(Mode::getXmlId)).forEach( accessMode -> {
      if(!processedModes.contains(accessMode)) {
        AccessGroupProperties accessProperties = linkSegmentType.getAccessProperties(accessMode);
        processedModes.addAll(accessProperties.getAccessModes());
        populateLinkSegmentTypeAccessGroupProperties(finalXmlTypeAccess, accessProperties);
      }
    });
        
    xmlLinkSegmentTypeList.add(xmlLinkSegmentType);
  }   
  
  /** Populate the XML </linksegmenttypes/> element
   * 
   * @param xmlLayerConfiguration to populate on
   * @param linkSegmentTypes to populate from
   */
  private void populateXmlLinkSegmentTypes(
          XMLElementLayerConfiguration xmlLayerConfiguration, MacroscopicLinkSegmentTypes linkSegmentTypes) {
    XMLElementLinkSegmentTypes xmlLinkSegmentTypes = xmlLayerConfiguration.getLinksegmenttypes();
    if(xmlLinkSegmentTypes == null) {
      xmlLinkSegmentTypes = new XMLElementLinkSegmentTypes();
      xmlLayerConfiguration.setLinksegmenttypes(xmlLinkSegmentTypes);
    }
    
    /* link segment type */
    var xmlLinkSegmentTypeList = xmlLinkSegmentTypes.getLinksegmenttypes();
    linkSegmentTypes.streamSortedBy(getPrimaryIdMapper().getLinkSegmentTypeIdMapper()).forEach(
        linkSegmentType -> populateXmlLinkSegmentType(xmlLinkSegmentTypeList, linkSegmentType));
  }  
  
  /** Populate the xml </physicalfeatures/> element
   * 
   * @param xmlMode the mode to populate
   * @param physicalModeFeatures to populate from
   */  
  private void populateModePhysicalFeatures(
          org.goplanit.xml.generated.v2.Mode xmlMode, PhysicalModeFeatures physicalModeFeatures) {
    XMLElementPhysicalFeatures xmlPhysicalFeatures = xmlMode.getPhysicalfeatures();
    if(xmlPhysicalFeatures == null) {
      xmlPhysicalFeatures = new XMLElementPhysicalFeatures();
      xmlMode.setPhysicalfeatures(xmlPhysicalFeatures);
    }
    
    try {
      /* motorisation type */
      xmlPhysicalFeatures.setMotorisationtype(
              XmlEnumConversionUtil.planitToXml(physicalModeFeatures.getMotorisationType()));
      /* track type */
      xmlPhysicalFeatures.setTracktype(XmlEnumConversionUtil.planitToXml(physicalModeFeatures.getTrackType()));
      /* vehicle type */
      xmlPhysicalFeatures.setVehicletype(XmlEnumConversionUtil.planitToXml(physicalModeFeatures.getVehicularType()));
    }catch(PlanItRunTimeException e) {
      LOGGER.severe(e.getMessage());
      LOGGER.severe("unable to set physical features on mode properties");
    }
    
  }  
  
  /** Populate the xml </usability features/> element
   * 
   * @param xmlMode the mode to populate
   * @param usabilityModeFeatures to populate from
   */    
  private void populateModeUsabilityFeatures(
          org.goplanit.xml.generated.v2.Mode xmlMode, UsabilityModeFeatures usabilityModeFeatures) {
    XMLElementUsabilityFeatures xmlUseFeatures = xmlMode.getUsabilityfeatures();
    if(xmlUseFeatures == null) {
      xmlUseFeatures = new XMLElementUsabilityFeatures();
      xmlMode.setUsabilityfeatures(xmlUseFeatures);
    }
    
    try {
      /* motorisation type */
      xmlUseFeatures.setUsedtotype(XmlEnumConversionUtil.planitToXml(usabilityModeFeatures.getUseOfType()));
      /* driver type, left out when not known */
      xmlUseFeatures.setDrivertype(XmlEnumConversionUtil.planitToXml(usabilityModeFeatures.getDriverType()));
    }catch(PlanItRunTimeException e) {
      LOGGER.severe(e.getMessage());
      LOGGER.severe("unable to set physical features on mode properties");
    }
  }  
  
  /**
   *  populate the xml /<mode/> element
   *  
   * @param xmlModesList to add mode to 
   * @param mode to populate from
   */    
  private void populateXmlMode(List<org.goplanit.xml.generated.v2.Mode> xmlModesList, Mode mode) {
    var xmlMode = new org.goplanit.xml.generated.v2.Mode();
    
    /* Xml id */
    xmlMode.setId(ModeXmlUtils.getXmlModeReference(mode, getPrimaryIdMapper().getModeIdMapper()));
    
    /* external id */
    if(mode.hasExternalId()) {
      xmlMode.setExternalid(mode.getExternalId());
    }
    
    /* max speed */
    xmlMode.setMaxspeed(mode.getMaximumSpeedKmH());
    
    /* name */
    if(mode.hasName()) {
      xmlMode.setName(mode.getName());
    }
    
    /* pcu */
    xmlMode.setPcu(mode.getPcu());
    
    /* predefined */
    xmlMode.setPredefined(mode.isPredefinedModeType());
    
    /* physical features */
    if(mode.hasPhysicalFeatures()) {
      populateModePhysicalFeatures(xmlMode, mode.getPhysicalFeatures()); 
    }
    
    /* usability features */
    if(mode.hasUseFeatures()) {
      populateModeUsabilityFeatures(xmlMode, mode.getUseFeatures());
    }
        
    xmlModesList.add(xmlMode);
  }  

  /** Populate the xml </modes/> element
   * 
   * @param modes to populate from
   */
  private void populateXmlModes(Modes modes) {
    XMLElementModes xmlModes = xmlRawNetwork.getConfiguration().getModes();
    if(xmlModes == null) {
      xmlModes = new XMLElementModes();
      xmlRawNetwork.getConfiguration().setModes(xmlModes);
    }
    
    /* modes*/
    var xmlModesList = xmlModes.getModes();
    modes.stream().sorted(Comparator.comparing(getPrimaryIdMapper().getModeIdMapper())).forEach(
            mode -> populateXmlMode(xmlModesList, mode));
  }          

  /** Populate the XML id of the XML network element
   * 
   * @param network to extract XML id from
   */
  private void populateXmlId(MacroscopicNetwork network) {
    /* xml id */    
    if(!network.hasXmlId()) {
      LOGGER.warning(String.format("Network has no XML id defined, adopting internally generated id %d instead",
              network.getId()));
      network.setXmlId(String.valueOf(network.getId()));
    }
    xmlRawNetwork.setId(getPrimaryIdMapper().getNetworkIdMapper().apply(network));
  }

  /**
   * Populate the link configuration for this network, i.e., the modes
   * 
   * @param modes to use to populate the XML elements
   */
  protected void populateXmlConfiguration(Modes modes) {
    XMLElementConfiguration xmlConfiguration = xmlRawNetwork.getConfiguration();
    if(xmlConfiguration == null) {
      xmlConfiguration = new XMLElementConfiguration();
      xmlRawNetwork.setConfiguration(xmlConfiguration);
    }
    
    /* modes */
    populateXmlModes(modes);

  }  
  
  /**
   * Populate the layer configuration for this network, i.e., link segment types
   * 
   * @param xmlNetworkLayer to add types to
   * @param linkSegmentTypes to use to populate the XML elements
   */
  protected void populateXmlLayerConfiguration(
          XMLElementInfrastructureLayer xmlNetworkLayer, MacroscopicLinkSegmentTypes linkSegmentTypes) {
    XMLElementLayerConfiguration xmlLayerConfiguration = xmlNetworkLayer.getLayerconfiguration();
    if(xmlLayerConfiguration == null) {
      xmlLayerConfiguration = new XMLElementLayerConfiguration();
      xmlNetworkLayer.setLayerconfiguration(xmlLayerConfiguration);
    }
    
    /* link segment types */
    populateXmlLinkSegmentTypes(xmlLayerConfiguration, linkSegmentTypes);
  }     
  
  /**
   * Populate the network layer
   * 
   * @param xmlInfrastructureLayers to add xml layer to 
   * @param physicalNetworkLayer to populate from
   * @param network to extract from
     */
  protected void populateXmlNetworkLayer(
          final XMLElementInfrastructureLayers xmlInfrastructureLayers,
          MacroscopicNetworkLayerImpl physicalNetworkLayer,
          MacroscopicNetwork network) {

    XMLElementInfrastructureLayer xmlNetworkLayer = new XMLElementInfrastructureLayer();
    xmlInfrastructureLayers.getLayers().add(xmlNetworkLayer);
    
    /* XML id */
    xmlNetworkLayer.setId(getPrimaryIdMapper().getNetworkLayerIdMapper().apply(physicalNetworkLayer));
    
    /* External id */
    if(physicalNetworkLayer.hasExternalId()) {
      xmlNetworkLayer.setExternalid(physicalNetworkLayer.getExternalId());
    }
    
    /* supported modes */
    if(!physicalNetworkLayer.hasSupportedModes()) {
      LOGGER.severe(String.format("%s Network layer has no supported modes, skip persistence",currLayerLogPrefix));
      return;
    }
    
    String xmlModesStr = ModeXmlUtils.getXmlModeReferences(
        physicalNetworkLayer.getSupportedModes(), getPrimaryIdMapper().getModeIdMapper());
    LOGGER.info(String.format("%s Supported modes: %s", currLayerLogPrefix, xmlModesStr));
    if(network.getTransportLayers().size()>1) {      
      xmlNetworkLayer.setModes(xmlModesStr);
    }
        
    /* layer configuration */    
    LOGGER.info(String.format("%s Link segment types: %d",
            currLayerLogPrefix, physicalNetworkLayer.linkSegmentTypes.size()));
    populateXmlLayerConfiguration(xmlNetworkLayer, physicalNetworkLayer.linkSegmentTypes);

    /* links */
    LOGGER.info(String.format("%s Links: %d", currLayerLogPrefix, physicalNetworkLayer.getLinks().size()));
    LOGGER.info(String.format("%s Link segments: %d",
            currLayerLogPrefix, physicalNetworkLayer.getLinkSegments().size()));
    populateXmlLinks(xmlNetworkLayer, physicalNetworkLayer.getLinks());
        
    /* nodes */
    LOGGER.info(String.format("%s Nodes: %d", currLayerLogPrefix, physicalNetworkLayer.getNodes().size()));
    populateXmlNodes(xmlNetworkLayer, physicalNetworkLayer.getNodes());

    /* banned turns */
    LOGGER.info(String.format("%s Banned turns: %d", currLayerLogPrefix,
        physicalNetworkLayer.getBannedTurns().size()));
    populateXmlTurns(xmlNetworkLayer, physicalNetworkLayer.getBannedTurns());

    /* spatial movements that belong to no intersection */
    populateXmlIndependentMovements(xmlNetworkLayer, physicalNetworkLayer);

    /* intersections */
    LOGGER.info(String.format("%s Intersections: %d", currLayerLogPrefix,
        physicalNetworkLayer.getIntersections().size()));
    populateXmlIntersections(xmlNetworkLayer, physicalNetworkLayer.getIntersections());

    /* toll roads */
    LOGGER.info(String.format("%s Toll roads: %d", currLayerLogPrefix, physicalNetworkLayer.getTollRoads().size()));
    populateXmlTollRoads(xmlNetworkLayer, physicalNetworkLayer.getTollRoads());
  }


  /** Populate the available network layers
   * 
   * @param network to extract layers from and populate xml
   */
  protected void populateXmlNetworkLayers(MacroscopicNetwork network) {
    
    XMLElementInfrastructureLayers xmlInfrastructureLayers = xmlRawNetwork.getInfrastructurelayers();
    if(xmlInfrastructureLayers == null) {
      xmlRawNetwork.setInfrastructurelayers(new XMLElementInfrastructureLayers());
      xmlInfrastructureLayers = xmlRawNetwork.getInfrastructurelayers();
    }
    
    /* srs name */
    xmlInfrastructureLayers.setSrsname(
        PlanitCrsUtils.extractSrsName(getDestinationCoordinateReferenceSystem()));
    
    LOGGER.info("Network layers:" + network.getTransportLayers().size());
    final var finalXmlInfrastructureLayers = xmlInfrastructureLayers;
    network.getTransportLayers().streamSortedBy(getPrimaryIdMapper().getNetworkLayerIdMapper()).forEach(layer -> {
      if(layer instanceof MacroscopicNetworkLayerImpl) {
        MacroscopicNetworkLayerImpl physicalNetworkLayer = ((MacroscopicNetworkLayerImpl)layer);
        
        /* XML id */
        if(physicalNetworkLayer.getXmlId() == null) {
          LOGGER.warning(String.format("Network layer has no XML id defined, adopting internally generated id %d " +
                  "instead",physicalNetworkLayer.getId()));
          physicalNetworkLayer.setXmlId(String.valueOf(physicalNetworkLayer.getId()));
        }
        this.currLayerLogPrefix = LoggingUtils.surroundWithBrackets(
                "layer: "+ getPrimaryIdMapper().getNetworkLayerIdMapper().apply(physicalNetworkLayer));
                        
        populateXmlNetworkLayer(finalXmlInfrastructureLayers, physicalNetworkLayer, network);
      }else {
        LOGGER.severe(String.format("Unsupported macroscopic infrastructure layer %s encountered",
                getPrimaryIdMapper().getNetworkLayerIdMapper().apply(layer)));
      }
    });
  }

  /** Constructor 
   * 
   * @param xmlRawNetwork to populate with PLANit network when persisting
   */
  protected PlanitNetworkWriter(XMLElementMacroscopicNetwork xmlRawNetwork) {
    this(null, CountryNames.GLOBAL, xmlRawNetwork);
  }

  /** Constructor 
   * 
   * @param networkPath to persist network on
   * @param xmlRawNetwork to populate with PLANit network when persisting
   */
  protected PlanitNetworkWriter(String networkPath, XMLElementMacroscopicNetwork xmlRawNetwork) {
    this(networkPath, CountryNames.GLOBAL, xmlRawNetwork);
  }
    
  /** Constructor 
   * 
   * @param networkPath to persist network on
   * @param countryName to optimise projection for (if available, otherwise ignore)
   * @param xmlRawNetwork to populate with PLANit network when persisting
   */
  protected PlanitNetworkWriter(
          String networkPath, String countryName, XMLElementMacroscopicNetwork xmlRawNetwork) {
    this(new PlanitNetworkWriterSettings(
            networkPath, PlanitNetworkWriterSettings.DEFAULT_NETWORK_XML, countryName), xmlRawNetwork);
  }

  /** Constructor
   *
   * @param settings to use
   * @param xmlRawNetwork to populate with PLANit network when persisting
   */
  protected PlanitNetworkWriter(PlanitNetworkWriterSettings settings, XMLElementMacroscopicNetwork xmlRawNetwork) {
    super(IdMapperType.XML);
    this.settings = settings;
    this.xmlRawNetwork = xmlRawNetwork;
  }

  /**
   * @return network id mapper
   */
  @Override
  public NetworkIdMapper getPrimaryIdMapper() {
    return getComponentIdMappers().getNetworkIdMappers();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void write(LayeredNetwork<?,?> network)  {
    
    /* currently we only support macroscopic infrastructure networks */
    if(!(network instanceof MacroscopicNetwork)) {
      throw new PlanItRunTimeException("Currently the PLANit network writer only supports macroscopic " +
              "infrastructure networks, the provided network is not of this type");
    }    
    MacroscopicNetwork macroscopicNetwork = (MacroscopicNetwork)network;
    
    /* initialise */
    getComponentIdMappers().populateMissingIdMappers(getIdMapperType());
    getSettings().logSettings();
    prepareCoordinateReferenceSystem(
            macroscopicNetwork.getCoordinateReferenceSystem(),
            getSettings().getDestinationCoordinateReferenceSystem(),
            getSettings().getCountry(),
            true);
    LOGGER.info(String.format("Persisting PLANit network to: %s",
            Paths.get(getSettings().getOutputDirectory(), getSettings().getFileName()).toString()));
    
    /* xml id */
    populateXmlId(macroscopicNetwork);
    
    /* general configuration */
    populateXmlConfiguration(network.getModes());
    
    /* network layers */
    populateXmlNetworkLayers(macroscopicNetwork);
    
    /* persist */
    super.persist(xmlRawNetwork, XMLElementMacroscopicNetwork.class, PlanitSchema.MACROSCOPIC_NETWORK_XSD);
  }
  
  /**
   * {@inheritDoc}
   */
  @Override
  public void reset() {
    currLayerLogPrefix = null;
    xmlRawNetwork.setConfiguration(null);
    xmlRawNetwork.setInfrastructurelayers(null);
  }  
  
  // GETTERS/SETTERS
  
  /**
   * {@inheritDoc}
   */
  @Override
  public PlanitNetworkWriterSettings getSettings() {
    return this.settings;
  }

}
