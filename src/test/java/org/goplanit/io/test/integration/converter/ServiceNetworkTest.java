package org.goplanit.io.test.integration.converter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.logging.Logger;

import org.goplanit.io.converter.network.PlanitNetworkReader;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.service.PlanitServiceNetworkReader;
import org.goplanit.io.converter.service.PlanitServiceNetworkReaderFactory;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.ServiceNetwork;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.id.IdGenerator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test being able to read and write service networks
 * 
 * @author markr
 *
 */
public class ServiceNetworkTest {

  /** the logger */
  private static Logger LOGGER = null;

  private static final Path testCasePath = Path.of("src","test","resources","testcases");
  private static final Path serviceNetworkTestCasePath = Path.of(testCasePath.toString(),"getting_started", "service");
  private static final Path orderTestCasePath = Path.of(testCasePath.toString(),"service_network_test");

  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(ServiceNetworkTest.class);
    } 
  }

  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
    IdGenerator.reset();
  }
  
  /**
   * TODO: include a service network example in the getting started once there is a PT assignment module; until then
   * it is quite pointless. The resources are already under the getting started, as a reminder
   */
  @Test
  public void gettingStartedTestWithServices() {
    try {
      /* parent network */
      PlanitNetworkReader networkReader = PlanitNetworkReaderFactory.create();
      networkReader.getSettings().setInputDirectory(serviceNetworkTestCasePath.toString());
      MacroscopicNetwork parentNetwork = networkReader.read();
      
      /* the service network */
      PlanitServiceNetworkReader serviceNetworkReader = PlanitServiceNetworkReaderFactory.create(serviceNetworkTestCasePath.toString(), parentNetwork);
      ServiceNetwork serviceNetwork = serviceNetworkReader.read();
      
      /* tests */
      assertTrue(serviceNetwork.getTransportLayers().size()==1);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getServiceNodes().size()==2);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getServiceNodes().getByXmlId("s1")!=null);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getServiceNodes().getByXmlId("s2")!=null);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getLegs().size()==1);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getLegs().getByXmlId("l1")!=null);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getLegSegments().size()==2);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getLegSegments().getByXmlId("ls1")!=null);
      assertTrue(serviceNetwork.getTransportLayers().getFirst().getLegSegments().getByXmlId("ls1").getParent().getXmlId().equals("l1"));
      
    }catch(Exception e){
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }  


  /** read the network and service network in the given directory */
  private static ServiceNetwork readServiceNetwork(Path directory) {
    PlanitNetworkReader networkReader = PlanitNetworkReaderFactory.create();
    networkReader.getSettings().setInputDirectory(directory.toString());
    MacroscopicNetwork parentNetwork = networkReader.read();
    return PlanitServiceNetworkReaderFactory.create(directory.toString(), parentNetwork).read();
  }

  /**
   * The website's expanded example: each leg segment lists its physical link segments in the order travelled, so
   * each service node lies at the physical node where its leg segments start or end
   */
  @Test
  public void contiguousLegSegments() {
    var layer = readServiceNetwork(orderTestCasePath.resolve("contiguous")).getTransportLayers().getFirst();
    assertEquals(3, layer.getServiceNodes().size());
    assertEquals(2, layer.getLegs().size());
    assertEquals(3, layer.getLegSegments().size());
    for (var entry : List.of(List.of("1", "1"), List.of("2", "8"), List.of("3", "11"))) {
      var physicalNodes = layer.getServiceNodes().getByXmlId(entry.get(0)).getPhysicalParentNodes().stream()
          .map(n -> n.getXmlId()).collect(Collectors.toList());
      assertEquals(List.of(entry.get(1)), physicalNodes, "physical node of service node " + entry.get(0));
    }
  }

  /**
   * A leg segment whose physical link segments are not in the order travelled is rejected, rather than placing its
   * service nodes at the wrong physical nodes
   */
  @Test
  public void notContiguousLegSegmentIsRejected() {
    assertThrows(PlanItRunTimeException.class, () -> readServiceNetwork(orderTestCasePath.resolve("not_contiguous")));
  }

}
