package org.goplanit.io.converter.demands;

import org.goplanit.converter.BaseReaderImpl;
import org.goplanit.converter.demands.DemandsReader;
import org.goplanit.demands.Demands;
import org.goplanit.demands.DemandsModifierUtils;
import org.goplanit.io.converter.zoning.PlanitZoningReader;
import org.goplanit.io.input.PlanItInputBuilder;
import org.goplanit.io.xml.util.PlanitSchema;
import org.goplanit.io.xml.util.PlanitXmlJaxbParser;
import org.goplanit.network.LayeredNetwork;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.zoning.zonetozone.OdDemandMatrix;
import org.goplanit.zoning.zonetozone.OdDemands;
import org.goplanit.userclass.TravellerType;
import org.goplanit.userclass.UserClass;
import org.goplanit.utils.exceptions.PlanItException;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.misc.StringUtils;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.time.TimePeriod;
import org.goplanit.utils.wrapper.MapWrapper;
import org.goplanit.utils.zoning.OdZone;
import org.goplanit.utils.zoning.Zone;
import org.goplanit.xml.generated.v2.*;
import org.goplanit.zoning.Zoning;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.goplanit.io.converter.demands.TimePeriodXmlUtils.parseTimePeriod;

/**
 * Reader to parse PLANit demands from native XML format
 * 
 * @author markr
 *
 */
public class PlanitDemandsReader extends BaseReaderImpl<Demands> implements DemandsReader {

  /** the logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitDemandsReader.class.getCanonicalName());

  /**
   * Generate default traveller type if none defined in XML files
   * 
   * @return default XMLElementTravellerTypes instance
   */
  private static org.goplanit.xml.generated.v2.Travellertype generateDefaultXMLTravellerType() {
    var xmlTravellerType = new org.goplanit.xml.generated.v2.Travellertype();
    xmlTravellerType.setId(TravellerType.DEFAULT_XML_ID);
    xmlTravellerType.setName(TravellerType.DEFAULT_NAME);
    return xmlTravellerType;
  }  
  

  /**
   * Generate default user class if none defined in XML files
   * 
   * @return default XMLElementUserClasses object
   */
  private static org.goplanit.xml.generated.v2.Userclass generateDefaultUserClass() {
    var xmlUserclass = new org.goplanit.xml.generated.v2.Userclass();
    xmlUserclass.setName(UserClass.DEFAULT_NAME);
    xmlUserclass.setId(UserClass.DEFAULT_XML_ID);
    xmlUserclass.setModeref(Mode.DEFAULT_XML_ID);
    xmlUserclass.setTravellertyperef(TravellerType.DEFAULT_XML_ID);
    return xmlUserclass;
  }  
  
  /** parses the xml content in JAXB memory format */
  private final PlanitXmlJaxbParser<
      org.goplanit.xml.generated.v2.XMLElementMacroscopicDemand,?> xmlParser;

  /**
   * Initialise event listeners in case we want to make changes to the XML ids after parsing is complete, e.g., if the
   * parsed demands is going to be modified and saved to disk afterwards, then it is advisable to sync all XML ids to
   * the internal ids upon parsing because this avoids the risk of generating duplicate XML ids during editing of the
   * network (when XML ids are chosen to be synced to internal ids)
   */
  private void syncXmlIdsToIds() {
    LOGGER.info("Syncing PLANit demands XML ids to internally generated ids, overwriting original XML ids");
    DemandsModifierUtils.syncManagedIdEntitiesContainerXmlIdsToIds(demands);
  }
  
  /**
   * initialise the XML id trackers and populate them for the network and or zoning references, 
   * so we can lay indices on the XML id as well for quick lookups
   * 
   * @param network to use
   * @param zoning to use
   */
  private void initialiseParentXmlIdTrackers(LayeredNetwork<?,?> network, Zoning zoning) {
    initialiseSourceIdMap(Mode.class, Mode::getXmlId, network.getModes());
    initialiseZoneSourceIdMaps(zoning);
  } 
  
  /**
   * initialise the XML id trackers of generated PLANit entity types, so we can lay indices on the XML id as well
   * for quick lookups
   * 
   */
  private void initialiseXmlIdTrackers() {    
    initialiseSourceIdMap(UserClass.class, UserClass::getXmlId);   
    initialiseSourceIdMap(TravellerType.class, TravellerType::getXmlId);
    initialiseSourceIdMap(TimePeriod.class, TimePeriod::getXmlId);
  }   
  
  /**
   * Check if all required settings are indeed set by the user
   *
   */
  private void validateSettings() {
    PlanItRunTimeException.throwIfNull(getReferenceNetwork(),
            "Reference network is null for PLANit demands reader");
    PlanItRunTimeException.throwIfNull(getReferenceZoning(),
            "Reference zoning is null for PLANit demands reader");
  }  
  
  /**
   * Generate TravelerType objects from generated configuration object and store them
   * 
   * @param demandconfiguration to extract from
   */
  private void generateAndStoreTravelerTypes(final XMLElementDemandConfiguration demandconfiguration) {
    
    /* traveller types */
    XMLElementTravellerTypes xmlTravellertypes =
        (demandconfiguration.getTravellertypes() == null) ? new XMLElementTravellerTypes() :
            demandconfiguration.getTravellertypes();
    if (xmlTravellertypes.getTravellertypes().isEmpty()) {
      xmlTravellertypes.getTravellertypes().add(generateDefaultXMLTravellerType());
    }
    
    /* for each traveller type */
    for (var xmlTravellertype : xmlTravellertypes.getTravellertypes()) {
            
      /* PLANit traveller type */
      TravellerType travelerType = demands.travelerTypes.getFactory().registerNew(xmlTravellertype.getName());
      
      /* xml id */
      if(xmlTravellertype.getId() != null && !xmlTravellertype.getId().isBlank()) {
        travelerType.setXmlId(xmlTravellertype.getId());
      }            
      
      /* external id */
      if(xmlTravellertype.getExternalid() != null && !xmlTravellertype.getExternalid().isBlank()) {
        travelerType.setExternalId(xmlTravellertype.getExternalid());
      }      
            
      registerBySourceId(TravellerType.class, travelerType);      
    }
  }
  
  /**
   * Generate XMLElementUserClasses objects from generated configuration object and store them
   * 
   * @param demandConfiguration generated XMLElementDemandConfiguration object from demand XML input
   * @return the number of user classes
   */
  private int generateAndStoreUserClasses(final XMLElementDemandConfiguration demandConfiguration){

    /* user classes */
    XMLElementUserClasses xmlUserclasses =
            (demandConfiguration.getUserclasses() == null) ?
                    new XMLElementUserClasses() : demandConfiguration.getUserclasses();
    
    /* generate default if absent (and no more than one mode is used) */
    if (xmlUserclasses.getUserclasses().isEmpty()) {
      PlanItRunTimeException.throwIf(getReferenceNetwork().getModes().size() > 1,
              "user classes must be explicitly defined when more than one mode is defined");
      PlanItRunTimeException.throwIf(demands.travelerTypes.size() > 1,
              "user classes must be explicitly defined when more than one traveller type is defined");
      
      var xmlUserClass = generateDefaultUserClass();
      /* the default user class adopts the network's single mode, whatever its XML id */
      var singleMode = getReferenceNetwork().getModes().getFirst();
      xmlUserClass.setModeref(singleMode.getXmlId());
      LOGGER.info(String.format("No user class defined, default user class adopts the single mode available in " +
          "the network: %s (XML id %s)", singleMode.getName(), singleMode.getXmlId()));
      xmlUserClass.setTravellertyperef(demands.travelerTypes.getFirst().getXmlId());
      xmlUserclasses.getUserclasses().add(xmlUserClass);
    }
    
    /* USER CLASS */
    for (var xmlUserclass : xmlUserclasses.getUserclasses()) {
      if(xmlUserclass.getTravellertyperef()==null) {
        PlanItRunTimeException.throwIf(demands.travelerTypes.size() > 1,
            String.format("User class %s has no traveller type specified, but more than one traveller type possible",
                    xmlUserclass.getId()));
      }else {
        PlanItRunTimeException.throwIf(getBySourceId(
                TravellerType.class, xmlUserclass.getTravellertyperef()) == null,
            "travellertyperef value of " + xmlUserclass.getTravellertyperef() + " referenced by user class "
                    + xmlUserclass.getName() + " but not defined");
      }
      /* mode ref, adopting the network's single mode when absent */
      if (xmlUserclass.getModeref() == null) {
        PlanItRunTimeException.throwIf(getReferenceNetwork().getModes().size() > 1, "User class "
                + xmlUserclass.getId() + " has no mode specified, but more than one mode possible");
        var singleMode = getReferenceNetwork().getModes().getFirst();
        xmlUserclass.setModeref(singleMode.getXmlId());
        LOGGER.info(String.format("User class %s has no mode, adopts the single mode available in the network: " +
            "%s (XML id %s)", xmlUserclass.getId(), singleMode.getName(), singleMode.getXmlId()));
      }
      String xmlModeIdRef = xmlUserclass.getModeref();
      Mode userClassMode = getBySourceId(Mode.class, xmlModeIdRef);
      PlanItRunTimeException.throwIf(userClassMode == null,"User class %s refers to mode %s " +
              "which has not been defined", xmlUserclass.getId(), xmlModeIdRef );
           
      /* traveller type ref, adopting the single traveller type when absent: the one defined, or the default one */
      if (xmlUserclass.getTravellertyperef() == null) {
        var singleTravellerType = demands.travelerTypes.getFirst();
        xmlUserclass.setTravellertyperef(singleTravellerType.getXmlId());
        if (demandConfiguration.getTravellertypes() != null) {
          LOGGER.info(String.format("User class %s has no traveller type, adopts the single traveller type " +
              "available: %s (XML id %s)", xmlUserclass.getId(), singleTravellerType.getName(),
              singleTravellerType.getXmlId()));
        }
      }
      TravellerType travellerType = getBySourceId(TravellerType.class, xmlUserclass.getTravellertyperef());
                 
      UserClass userClass = demands.userClasses.getFactory().registerNew(
              xmlUserclass.getName(), userClassMode, travellerType);
      
      /* xml id */
      if(xmlUserclass.getId() != null && !xmlUserclass.getId().isBlank()) {
        userClass.setXmlId(xmlUserclass.getId());
      }              
      
      /* external id */
      if(xmlUserclass.getExternalid() != null && !xmlUserclass.getExternalid().isBlank()) {
        userClass.setExternalId(xmlUserclass.getExternalid());
      }        
      
      registerBySourceId(UserClass.class, userClass);
    }
    return xmlUserclasses.getUserclasses().size();
  }  
  
  /**
   * Generate a Map of TimePeriod objects from generated configuration object
   * 
   * @param demandConfiguration generated XMLElementDemandConfiguration object from demand XML input
   */
  private void generateTimePeriodMap(final XMLElementDemandConfiguration demandConfiguration) {
    
    /* time periods */
    var xmlTimeperiods = demandConfiguration.getTimeperiods();

    LocalTime defaultStartTime = LocalTime.MIN;
    
    /* time period */
    for (var xmlTimePeriod : xmlTimeperiods.getTimeperiods()) {
      var timePeriod = parseTimePeriod(xmlTimePeriod, defaultStartTime, demands.timePeriods);
      registerBySourceId(TimePeriod.class, timePeriod);
    }
  }  
  
  
  /**
   * Split a separated list, ignoring white space around entries and empty entries
   *
   * @param value to split
   * @param separator between entries, taken literally
   * @return entries
   */
  private static List<String> splitEntries(String value, String separator) {
    PlanItRunTimeException.throwIf(separator.isEmpty(), "Empty separator in OD matrix");
    final var entries = new ArrayList<String>();
    int start = 0;
    while (start <= value.length()) {
      int end = value.indexOf(separator, start);
      if (end < 0) {
        end = value.length();
      }
      final var entry = value.substring(start, end).trim();
      if (!entry.isEmpty()) {
        entries.add(entry);
      }
      start = end + separator.length();
    }
    return entries;
  }

  /**
   * Collect the zones of a matrix's zone order
   *
   * @param xmlZoneOrder to collect from, may be null
   * @param xmlIdZoneMap OD zones by XML id
   * @param matrixLabel describing the matrix for messages
   * @return zones in order, null when the matrix has no zone order
   */
  private static List<Zone> collectZoneOrder(
      ZoneOrderType xmlZoneOrder, MapWrapper<String, OdZone> xmlIdZoneMap, String matrixLabel) {
    if (xmlZoneOrder == null) {
      return null;
    }
    final var separator = xmlZoneOrder.getSep() == null ? PlanItInputBuilder.DEFAULT_SEPARATOR : xmlZoneOrder.getSep();
    final var zoneOrder = new ArrayList<Zone>();
    final var listed = new HashSet<Zone>();
    for (var ref : splitEntries(xmlZoneOrder.getValue() == null ? "" : xmlZoneOrder.getValue(), separator)) {
      final Zone zone = xmlIdZoneMap.get(ref);
      PlanItRunTimeException.throwIf(zone == null, "%s: zoneorder lists %s, which names no OD zone", matrixLabel, ref);
      PlanItRunTimeException.throwIf(!listed.add(zone), "%s: zoneorder lists %s more than once", matrixLabel, ref);
      zoneOrder.add(zone);
    }
    PlanItRunTimeException.throwIf(zoneOrder.isEmpty(), "%s: zoneorder lists no zones", matrixLabel);
    return zoneOrder;
  }

  /**
   * Check the refs of a matrix's origin elements, or of one row's destination elements: either all have a ref, or none
   * has and there is one element per zone of the matrix's zone order
   *
   * @param refs of the elements, null where absent
   * @param elementName for messages, such as {@code <o>}
   * @param scope of the elements for messages, such as "matrix"
   * @param zoneOrder of the matrix, null when it has none
   * @param matrixLabel describing the matrix for messages
   * @return true when the elements have refs, false when they follow the zone order
   */
  private static boolean matrixElementsHaveRefs(
      List<String> refs, String elementName, String scope, List<Zone> zoneOrder, String matrixLabel) {
    long withRef = refs.stream().filter(ref -> ref != null).count();
    PlanItRunTimeException.throwIf(withRef != 0 && withRef != refs.size(),
        "%s: in a %s, either every %s has a ref or none has", matrixLabel, scope, elementName);
    if (withRef == 0 && !refs.isEmpty()) {
      PlanItRunTimeException.throwIf(zoneOrder == null,
          "%s: %s elements without ref follow the matrix's zoneorder, which it does not have", matrixLabel,
          elementName);
      PlanItRunTimeException.throwIf(refs.size() != zoneOrder.size(),
          "%s: %d %s elements without ref in %s, one for each of the %d zones in the zoneorder required",
          matrixLabel, refs.size(), elementName, scope, zoneOrder.size());
    }
    return withRef != 0;
  }

  /**
   * Find the zone a matrix element refers to
   *
   * @param xmlIdZoneMap OD zones by XML id
   * @param ref to find
   * @param role origin or destination, for messages
   * @param zonesInOrder zones of the matrix's zone order, null when it has none; when present, the zone must be one
   * @param matrixLabel describing the matrix for messages
   * @return zone, an exception is thrown when no OD zone has this XML id or the zone order does not list it
   */
  private static Zone findMatrixZone(
      MapWrapper<String, OdZone> xmlIdZoneMap, String ref, String role, Set<Zone> zonesInOrder, String matrixLabel) {
    final Zone zone = xmlIdZoneMap.get(ref);
    PlanItRunTimeException.throwIf(zone == null, "%s: %s ref %s names no OD zone", matrixLabel, role, ref);
    PlanItRunTimeException.throwIf(zonesInOrder != null && !zonesInOrder.contains(zone),
        "%s: %s ref %s is not in the matrix's zoneorder", matrixLabel, role, ref);
    return zone;
  }

  /**
   * Parse the values of one matrix row and set them for the zone order's destinations
   *
   * @param rowValues values of the row
   * @param originZone origin of the row
   * @param zoneOrder destinations, in the order of the values
   * @param pcu number of PCUs for current mode of travel
   * @param odDemandMatrix to update
   * @param matrixLabel describing the matrix for messages
   */
  private static void populateMatrixRow(List<String> rowValues, Zone originZone, List<Zone> zoneOrder,
      double pcu, OdDemandMatrix odDemandMatrix, String matrixLabel) {
    PlanItRunTimeException.throwIf(rowValues.size() != zoneOrder.size(),
        "%s: row of origin %s has %d values, one for each of the %d zones in the zoneorder required", matrixLabel,
        originZone.getXmlId(), rowValues.size(), zoneOrder.size());
    for (int column = 0; column < rowValues.size(); ++column) {
      odDemandMatrix.setValue(originZone, zoneOrder.get(column), Double.parseDouble(rowValues.get(column)) * pcu);
    }
  }

  /**
   * Update the demand matrix object from a generated OD matrix
   *
   * @param xmlOdMatrix XMLElementOdMatrix object generated from the input XML
   * @param pcu number of PCUs for current mode of travel
   * @param odDemandMatrix ODDemandMatrix object to be updated
   * @param matrixLabel describing the matrix, its time period and user class, for messages
   */
  private void populateDemandMatrix(
      final XMLElementOdMatrix xmlOdMatrix, final double pcu, OdDemandMatrix odDemandMatrix, String matrixLabel) {

    @SuppressWarnings("unchecked")
    MapWrapper<String, OdZone> xmlIdZoneMap =
        (MapWrapper<String, OdZone>) getSourceIdContainer(OdZone.getOdZoneIdClass());
    if (xmlOdMatrix instanceof XMLElementOdCellByCellMatrix) {

      /* cell-by-cell matrix: elements with refs or, without, following the zone order */
      final var xmlCellByCellMatrix = (XMLElementOdCellByCellMatrix) xmlOdMatrix;
      final var zoneOrder = collectZoneOrder(xmlCellByCellMatrix.getZoneorder(), xmlIdZoneMap, matrixLabel);
      final Set<Zone> zonesInOrder = zoneOrder == null ? null : new HashSet<>(zoneOrder);
      final var xmlOrigins = xmlCellByCellMatrix.getOS();
      final boolean originsByRef = matrixElementsHaveRefs(
          xmlOrigins.stream().map(xmlOrigin -> xmlOrigin.getRef()).collect(Collectors.toList()),
          "<o>", "matrix", zoneOrder, matrixLabel);
      for (int originIndex = 0; originIndex < xmlOrigins.size(); ++originIndex) {
        final var xmlOrigin = xmlOrigins.get(originIndex);
        final Zone originZone = originsByRef ?
            findMatrixZone(xmlIdZoneMap, xmlOrigin.getRef(), "origin", zonesInOrder, matrixLabel) :
            zoneOrder.get(originIndex);

        final var xmlDestinations = xmlOrigin.getDS();
        final boolean destinationsByRef = matrixElementsHaveRefs(
            xmlDestinations.stream().map(xmlDestination -> xmlDestination.getRef()).collect(Collectors.toList()),
            "<d>", "row of origin " + originZone.getXmlId(), zoneOrder, matrixLabel);
        for (int destinationIndex = 0; destinationIndex < xmlDestinations.size(); ++destinationIndex) {
          final var xmlDestination = xmlDestinations.get(destinationIndex);
          final Zone destinationZone = destinationsByRef ?
              findMatrixZone(xmlIdZoneMap, xmlDestination.getRef(), "destination", zonesInOrder, matrixLabel) :
              zoneOrder.get(destinationIndex);
          odDemandMatrix.setValue(originZone, destinationZone, xmlDestination.getValue() * pcu);
        }
      }
    } else if (xmlOdMatrix instanceof XMLElementOdRowMatrix) {

      /* od row matrix: each row has a value for each zone of the zone order; rows with refs or, without, following
       * the zone order */
      final var xmlOdRowMatrix = ((XMLElementOdRowMatrix) xmlOdMatrix);
      final var zoneOrder = collectZoneOrder(xmlOdRowMatrix.getZoneorder(), xmlIdZoneMap, matrixLabel);
      PlanItRunTimeException.throwIf(zoneOrder == null, "%s: row matrix has no zoneorder, which it requires" +
          " (a v1 row matrix gives one only when all its rows have a ref)", matrixLabel);
      final Set<Zone> zonesInOrder = new HashSet<>(zoneOrder);
      final String separator = (xmlOdRowMatrix.getDs() == null) ?
          PlanItInputBuilder.DEFAULT_SEPARATOR: xmlOdRowMatrix.getDs();
      final var xmlOdRows = xmlOdRowMatrix.getOdrows();
      final boolean rowsByRef = matrixElementsHaveRefs(
          xmlOdRows.stream().map(xmlOdRow -> xmlOdRow.getRef()).collect(Collectors.toList()),
          "<odrow>", "matrix", zoneOrder, matrixLabel);
      for (int rowIndex = 0; rowIndex < xmlOdRows.size(); ++rowIndex) {
        final var xmlOdRow = xmlOdRows.get(rowIndex);
        final Zone originZone = rowsByRef ?
            findMatrixZone(xmlIdZoneMap, xmlOdRow.getRef(), "origin", zonesInOrder, matrixLabel) :
            zoneOrder.get(rowIndex);
        populateMatrixRow(
            splitEntries(xmlOdRow.getValue(), separator), originZone, zoneOrder, pcu, odDemandMatrix, matrixLabel);
      }

    } else if (xmlOdMatrix instanceof XMLElementOdRawMatrix) {

      /* raw matrix: all values, rows and columns following the zone order */
      final var xmlRawMatrix = (XMLElementOdRawMatrix) xmlOdMatrix;
      final var zoneOrder = collectZoneOrder(xmlRawMatrix.getZoneorder(), xmlIdZoneMap, matrixLabel);
      PlanItRunTimeException.throwIf(zoneOrder == null, "%s: raw matrix has no zoneorder, which it requires",
          matrixLabel);
      final var xmlValues = xmlRawMatrix.getValues();
      final String originSeparator =
          (xmlValues.getOs() == null) ? PlanItInputBuilder.DEFAULT_SEPARATOR : xmlValues.getOs();
      final String destinationSeparator =
          (xmlValues.getDs() == null) ? PlanItInputBuilder.DEFAULT_SEPARATOR: xmlValues.getDs();
      final String rawValues = xmlValues.getValue() == null ? "" : xmlValues.getValue();
      final int numberOfZones = zoneOrder.size();
      if (originSeparator.equals(destinationSeparator)) {
        final var allValues = splitEntries(rawValues, originSeparator);
        PlanItRunTimeException.throwIf(allValues.size() != numberOfZones * numberOfZones,
            "%s: raw matrix has %d values, %d required for the %d zones in the zoneorder", matrixLabel,
            allValues.size(), numberOfZones * numberOfZones, numberOfZones);
        for (int row = 0; row < numberOfZones; ++row) {
          populateMatrixRow(allValues.subList(row * numberOfZones, (row + 1) * numberOfZones), zoneOrder.get(row),
              zoneOrder, pcu, odDemandMatrix, matrixLabel);
        }
      } else {
        final var rows = splitEntries(rawValues, originSeparator);
        PlanItRunTimeException.throwIf(rows.size() != numberOfZones,
            "%s: raw matrix has %d rows, one for each of the %d zones in the zoneorder required", matrixLabel,
            rows.size(), numberOfZones);
        for (int row = 0; row < numberOfZones; ++row) {
          populateMatrixRow(splitEntries(rows.get(row), destinationSeparator), zoneOrder.get(row), zoneOrder, pcu,
              odDemandMatrix, matrixLabel);
        }
      }
    }
  }
  
  /** settings for the reader */
  protected final PlanitDemandsReaderSettings settings;
  
  /** the demands to populate */
  protected Demands demands;

  /**
   * Reference network to use when demand relate to network entities
   */
  protected LayeredNetwork<?, ?> referenceNetwork;

  /**
   * Reference zoning to use when demands relate to zoning entities
   */
  protected Zoning referenceZoning;

  /** zoning reader provides alternative way to obtain reference zoning and reference network in case not available upon
   * construction. When using a reader, reference zoning and network are expected to remain null.
   */
  protected PlanitZoningReader zoningReader;
  
  /** Set the demands to populate
   * 
   * @param demands to populate
   */
  protected void setDemands(final Demands demands) {
    this.demands = demands;
  }
  
  /**
   * Sets up all the configuration data from the XML demands file
   */
  protected void populateDemandConfiguration(){
    
    /* configuration element */
    final XMLElementDemandConfiguration demandConfiguration = xmlParser.getXmlRootElement().getDemandconfiguration();
    
    generateAndStoreTravelerTypes(demandConfiguration);
    generateAndStoreUserClasses(demandConfiguration);
    generateTimePeriodMap(demandConfiguration);
  }
  
  /**
   * Parses the demand contents of the XML
   * 
   * @throws PlanItException thrown if error 
   */
  protected void populateDemandContents() throws PlanItException {
    final List<XMLElementOdMatrix> oddemands =
            xmlParser.getXmlRootElement().getOddemands().getOdcellbycellmatrixesAndOdrowmatrixesAndOdrawmatrixes();
        
    /* od matrix */
    for (final XMLElementOdMatrix xmlOdMatrix : oddemands) {
      
      /* user class ref */
      UserClass userClass = null;  
      if(xmlOdMatrix.getUserclassref() == null) {
        PlanItException.throwIf(demands.userClasses.size()>1,"user class must be explicitly set on " +
                "od matrix when more than one user class exists");
        userClass = demands.userClasses.getFirst();
      }else {
        final String userClassXmlIdRef = xmlOdMatrix.getUserclassref();
        userClass = getBySourceId(UserClass.class, userClassXmlIdRef);        
      }
      PlanItException.throwIf(userClass==null, "referenced user class on od matrix not available");
      final Mode mode = userClass.getMode();
      
      /* time period ref */
      final String timePeriodXmlIdRef = xmlOdMatrix.getTimeperiodref();
      PlanItException.throwIf(timePeriodXmlIdRef==null, "time period must always be referenced " +
              "on od matrix");
      final TimePeriod timePeriod = getBySourceId(TimePeriod.class, timePeriodXmlIdRef);
      PlanItException.throwIf(timePeriod==null, "referenced time period on od matrix not available");
      
      /* create od matrix instance */
      var odZones = getReferenceZoning().getOdZones();
      OdDemandMatrix odDemandMatrix = new OdDemandMatrix(odZones);
      /* populate */
      var matrixLabel = String.format("OD matrix of time period %s and user class %s",
          timePeriod.getXmlId(), userClass.getXmlId());
      populateDemandMatrix(xmlOdMatrix, mode.getPcu(), odDemandMatrix, matrixLabel);
      /* register */
      OdDemands duplicate = demands.registerOdDemandPcuHour(timePeriod, mode, odDemandMatrix);
      if(duplicate != null) {
        throw new PlanItException(String.format("Multiple OD demand matrix encountered for mode-time period " +
                "combination %s:%s this is not allowed",mode.getXmlId(), timePeriod.getXmlId()));
      }
    }
  }  
  
  /** XSD to validate input XML files against, the latest version's on goplanit.org */
  public static final String DEMAND_XSD_FILE = PlanitSchema.MACROSCOPIC_DEMAND_XSD_SCHEMA_URI_DEV;


  /** Constructor where file has already been parsed and we only need to convert from raw XML objects to PLANit memory
   * model
   * 
   * @param xmlMacroscopicDemands to extract from
   * @param network reference network for the demands to read
   * @param zoning reference zoning for the demands to read 
   * @param demandsToPopulate to populate
   */
  public PlanitDemandsReader(
      final XMLElementMacroscopicDemand xmlMacroscopicDemands,
      final LayeredNetwork<?, ?> network,
      final Zoning zoning,
      final Demands demandsToPopulate){
    this(new PlanitDemandsReaderSettings(), network, zoning, demandsToPopulate);
    this.xmlParser.setXmlRootElement(xmlMacroscopicDemands);
  }

  /** Constructor where parsing will be based upon the settings and already present compatible network and zoning
   *
   * @param demandsSettings to use
   * @param network reference network for the demands to read
   * @param zoning reference zoning for the demands to read
   * @param demandsToPopulate to populate
   */
  public PlanitDemandsReader(
          final PlanitDemandsReaderSettings demandsSettings,
          final LayeredNetwork<?, ?> network,
          final Zoning zoning,
          final Demands demandsToPopulate){
    this.xmlParser = new PlanitXmlJaxbParser<>(
        org.goplanit.xml.generated.v2.XMLElementMacroscopicDemand.class,
        org.goplanit.xml.generated.v1.XMLElementMacroscopicDemand.class);

    this.settings = demandsSettings;

    setDemands(demandsToPopulate);

    this.zoningReader = null;
    this.referenceNetwork = network;
    this.referenceZoning = zoning;
  }

  /** Constructor where parsing will be based upon the settings and zoning reader provides zoning (and network)
   *
   * @param demandsSettings to use
   * @param zoningReader to construct zoning (and network) from
   */
  public PlanitDemandsReader(
          final PlanitDemandsReaderSettings demandsSettings,
          final PlanitZoningReader zoningReader){
    this(demandsSettings, null, null,null);
    setDemands(null);
    this.zoningReader = zoningReader;
  }

  /** Parse the XMLand populate the demands memory model
   *
   */
  @Override
  public Demands read() {
    
    try {

      /* prep reference network and zoning to populate based on network reader if that is what we use */
      if(zoningReader != null){
        PlanItRunTimeException.throwIf(referenceNetwork!=null, "Expected reference network to be " +
                "null when using zoning reader on PLANit demands reader");
        PlanItRunTimeException.throwIf(referenceZoning!=null, "Expected reference zoning to be" +
                " null when using zoning reader on PLANit demands reader");
        LOGGER.info("Parsing zoning using zoning reader to prepare Demands reader run");
        this.referenceZoning = zoningReader.read();
        this.referenceNetwork = zoningReader.getReferenceNetwork();
        setDemands(new Demands(getReferenceNetwork().getNetworkGroupingTokenId()));
      }

      /* verify completeness of inputs */
      validateSettings();
            
      initialiseParentXmlIdTrackers(getReferenceNetwork(), getReferenceZoning());
      initialiseXmlIdTrackers();
      
      xmlParser.initialiseAndParseXmlRootElement(settings.getInputSource(), settings.getXmlFileExtension());
      
      /* xml id */
      String demandsXmlId = xmlParser.getXmlRootElement().getId();
      if(StringUtils.isNullOrBlank(demandsXmlId)) {
        LOGGER.warning(String.format("Demands has no XML id defined, adopting internally generated id %d instead",
                demands.getId()));
        demandsXmlId = String.valueOf(demands.getId());
      }
      demands.setXmlId(demandsXmlId);        
      
      /* configuration */
      populateDemandConfiguration();
      
      /* demands */
      populateDemandContents();

      if(getSettings().isSyncXmlIdsToIds()){
        syncXmlIdsToIds();
      }

      /* log stats */
      demands.logInfo(LoggingUtils.demandsPrefix(demands.getId()));
      
      /* free */
      xmlParser.clearXmlContent();           

    } catch (final Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      throw new PlanItRunTimeException("Error when populating demands in PLANitIO",e);
    }
    
    return demands;
  } 
  

  /**
   * {@inheritDoc}
   */
  @Override
  public PlanitDemandsReaderSettings getSettings() {
    return settings;
  }

  /**
   * {@inheritDoc}
   */  
  @Override
  public void reset() {
  }

  /**
   * Each demands reader ensures its demands relate to a zoning, which this gives once reading is complete. The
   * converter uses it to pass that zoning to the writer, which needs the same zoning, so the user does not have to do
   * that by hand
   */
  @Override
  public Zoning getReferenceZoning() {
    return this.referenceZoning;
  }

  /** Collect reference network used
   *
   * @return reference network
   */
  public LayeredNetwork<?, ?> getReferenceNetwork() {
    return referenceNetwork;
  }


  /** Set reference network to use
   *
   * @param referenceNetwork to use
   */
  public void setReferenceNetwork(final MacroscopicNetwork referenceNetwork) {
    this.referenceNetwork = referenceNetwork;
  }

  /** Set reference zoning to use
   *
   * @param referenceZoning to use
   */
  public void setReferenceZoning(final Zoning referenceZoning) {
    this.referenceZoning = referenceZoning;
  }
}
