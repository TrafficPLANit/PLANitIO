package org.goplanit.io.test.integration.converter;

import java.nio.file.Path;
import java.time.LocalTime;
import java.util.logging.Logger;

import org.goplanit.io.converter.network.PlanitNetworkReader;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.service.PlanitRoutedServicesReader;
import org.goplanit.io.converter.service.PlanitRoutedServicesReaderFactory;
import org.goplanit.io.converter.service.PlanitRoutedServicesWriterFactory;
import org.goplanit.io.converter.service.PlanitServiceNetworkReader;
import org.goplanit.io.converter.service.PlanitServiceNetworkReaderFactory;
import org.goplanit.io.input.PlanItInputBuilder;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.Network;
import org.goplanit.network.ServiceNetwork;
import org.goplanit.project.CustomPlanItProject;
import org.goplanit.utils.service.routed.*;
import org.goplanit.service.routed.RoutedServices;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.math.Precision;
import org.goplanit.utils.mode.PredefinedModeType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test being able to read and write routed services on top of a service network
 * 
 * @author markr
 *
 */
public class RoutedServicesTest {

  /** the logger */
  private static Logger LOGGER = null;

  private static final Path testCasePath = Path.of("src","test","resources","testcases");
  private static final Path routedServicesTestCasePath = Path.of(testCasePath.toString(),"getting_started", "service");

  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(RoutedServicesTest.class);
    } 
  }

  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
    IdGenerator.reset();
  }
  
  /**
   * TODO: include a routed services example in the getting started once there is a PT assignment module; until then
   * it is quite pointless. The resources are already under the getting started, as a reminder
   */
  @Test
  public void gettingStartedTestWithRoutedServices() {
    try {
      /* parent network */
      PlanitNetworkReader networkReader = PlanitNetworkReaderFactory.create();
      networkReader.getSettings().setInputDirectory(routedServicesTestCasePath.toString());
      MacroscopicNetwork parentNetwork = networkReader.read();
      
      /* the service network */
      PlanitServiceNetworkReader serviceNetworkReader = PlanitServiceNetworkReaderFactory.create(routedServicesTestCasePath.toString(), parentNetwork);
      ServiceNetwork serviceNetwork = serviceNetworkReader.read();
      
      /* the routed services */
      PlanitRoutedServicesReader routedServicesReader = PlanitRoutedServicesReaderFactory.create(routedServicesTestCasePath.toString(), serviceNetwork);
      RoutedServices routedServices = routedServicesReader.read();       
      
      /* general tests on the routed service top-level classes */
      assertTrue(routedServices.getLayers().size()==1);
      assertTrue(routedServices.getParentNetwork().getXmlId().equals(serviceNetwork.getXmlId()));
      assertTrue(routedServices.getLayers().getFirst().getParentLayer().getXmlId().equals(serviceNetwork.getTransportLayers().getFirst().getXmlId()));
      assertTrue(parentNetwork.getModes().get(PredefinedModeType.BUS)!=null);
      assertTrue(routedServices.getLayers().getFirst().getServicesByMode(parentNetwork.getModes().get(PredefinedModeType.BUS))!=null);
      RoutedModeServices busServices = routedServices.getLayers().getFirst().getServicesByMode(parentNetwork.getModes().get(PredefinedModeType.BUS));
      assertTrue(busServices.getMode().equals(parentNetwork.getModes().get(PredefinedModeType.BUS)));
      assertTrue(busServices.size()==2);
      /* run assertions on the service entries themselves*/
      
      RoutedService line4Service = busServices.firstMatch(service -> service.getXmlId().equals("line_4"));
      assertNotNull(line4Service);
      assertEquals(line4Service.getName(),"4");
      assertEquals(line4Service.getNameDescription(),"city to beach");
      assertEquals(line4Service.getServiceDescription(),"bus line running from the city to the beach directly");
      assertNotNull(line4Service.getTripInfo());
      RoutedServiceTripInfo line4TripInfo = line4Service.getTripInfo();
      assertEquals(line4TripInfo.hasScheduleBasedTrips(),false);
      assertEquals(line4TripInfo.hasFrequencyBasedTrips(),true);
      assertNotNull(line4TripInfo.getFrequencyBasedTrips());
      RoutedTripsFrequency line4FrequencyTrips = line4TripInfo.getFrequencyBasedTrips();
      assertEquals(line4FrequencyTrips.size(),1);
      assertNotNull(line4FrequencyTrips.getFirst());
      RoutedTripFrequency frequencyEntry = line4FrequencyTrips.getFirst();
      assertEquals(frequencyEntry.getFrequencyPerHour(),3, Precision.EPSILON_6);
      assertEquals(frequencyEntry.getNumberOfLegSegments(),1);
      assertTrue(frequencyEntry.getFirstLegSegment().equals(frequencyEntry.getLastLegSegment()));
      assertTrue(frequencyEntry.getFirstLegSegment().equals(frequencyEntry.getLegSegment(0)));
      
      RoutedService line4OppService = busServices.firstMatch(service -> service.getXmlId().equals("line_4_opp"));
      RoutedServiceTripInfo line4OppTripInfo = line4OppService.getTripInfo();
      assertEquals(line4OppTripInfo.hasScheduleBasedTrips(),true);
      assertEquals(line4OppTripInfo.hasFrequencyBasedTrips(),false);
      assertNotNull(line4OppTripInfo.getScheduleBasedTrips());
      RoutedTripsSchedule line4OppScheduledTrips = line4OppTripInfo.getScheduleBasedTrips();
      assertEquals(line4OppScheduledTrips.size(),1);
      assertNotNull(line4OppScheduledTrips.getFirst());
      RoutedTripSchedule scheduleEntry = line4OppScheduledTrips.getFirst();
      assertNotNull(scheduleEntry.getDepartures());
      RoutedTripDepartures scheduleDepartures = scheduleEntry.getDepartures();
      assertEquals(scheduleDepartures.size(),3);
      assertNotNull(scheduleDepartures.firstMatch(dep -> dep.getXmlId().equals("dep1")));
      assertNotNull(scheduleDepartures.firstMatch(dep -> dep.getXmlId().equals("dep2")));
      assertNotNull(scheduleDepartures.firstMatch(dep -> dep.getXmlId().equals("dep3")));
      assertEquals(scheduleEntry.getRelativeLegTimingsSize(),1);
      assertNotNull(scheduleEntry.getRelativeLegTiming(0));
      RelativeLegTiming relTiming = scheduleEntry.getRelativeLegTiming(0);
      assertEquals(relTiming.getDuration(),LocalTime.of(0, 3));
      assertEquals(relTiming.getDwellTime(),LocalTime.of(0, 2));
      assertNotNull(relTiming.getParentLegSegment());
      assertEquals(relTiming.getParentLegSegment().getXmlId(),"ls2");

      
    }catch(Exception e){
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }  
  
  /**
   * Instead of using converters, we go through a PLANit project instead, which is was most users would likely do. Here we simply test
   * if this process works without throwing exceptions and yielding non-null results.
   */
  @Test
  public void routedServicesViaPlanitProject() {  

    try {
      final CustomPlanItProject project = new CustomPlanItProject(new PlanItInputBuilder(routedServicesTestCasePath.toString()));
      
      /* physical network needed for service network... */
      MacroscopicNetwork network = (MacroscopicNetwork) project.createAndRegisterInfrastructureNetwork(Network.MACROSCOPIC_NETWORK);
      assertNotNull(network);
      /* service network needed for routed services... */
      ServiceNetwork serviceNetwork = project.createAndRegisterServiceNetwork(network);
      assertNotNull(serviceNetwork);
      assertFalse(serviceNetwork.getTransportLayers().isEmpty());
      RoutedServices routedServices = project.createAndRegisterRoutedServices(serviceNetwork);
      assertNotNull(routedServices);
      assertFalse(routedServices.getLayers().isEmpty());

    }catch(Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());      
      fail();
    }
  }


  /**
   * The website's expanded routed services example, on the website's expanded service network example: schedule and
   * frequency based trips, a departure after midnight, dwell times, a frequency per minute, and the external id of
   * the routed services as a whole
   */
  @Test
  public void websiteExampleWithScheduleAndFrequencyTrips() {
    var directory = Path.of(testCasePath.toString(), "service_network_test", "contiguous").toString();
    MacroscopicNetwork network = PlanitNetworkReaderFactory.create(directory).read();
    ServiceNetwork serviceNetwork = PlanitServiceNetworkReaderFactory.create(directory, network).read();
    RoutedServices routedServices = PlanitRoutedServicesReaderFactory.create(directory, serviceNetwork).read();

    assertEquals("rs1", routedServices.getXmlId());
    assertEquals("timetable_2026", routedServices.getExternalId());
    assertEquals(1, routedServices.getLayers().size());

    var layer = routedServices.getLayers().getFirst();
    assertEquals("bus_services", layer.getExternalId());
    var line4 = layer.streamServices().filter(service -> service.getXmlId().equals("line_4")).findFirst().orElseThrow();
    assertEquals("4", line4.getName());
    var schedule = line4.getTripInfo().getScheduleBasedTrips().stream().filter(trip -> trip.getXmlId().equals("scheduled_trips_line_4")).findFirst().orElseThrow();
    assertEquals(2, schedule.getDepartures().size());
    assertEquals(2, schedule.getRelativeLegTimingsSize());
    assertEquals(LocalTime.of(0, 0, 30), schedule.getDefaultDwellTime());
    var frequency = line4.getTripInfo().getFrequencyBasedTrips().stream().filter(trip -> trip.getXmlId().equals("frequency_based_trips_line_4")).findFirst().orElseThrow();
    assertEquals(3.0, frequency.getFrequencyPerHour(), Precision.EPSILON_6);
    assertEquals(2, frequency.getNumberOfLegSegments());

    /* 0.05 per minute is 3 per hour */
    var opposite = layer.streamServices().filter(service -> service.getXmlId().equals("line_4_opp")).findFirst().orElseThrow();
    var oppositeFrequency = opposite.getTripInfo().getFrequencyBasedTrips().stream().filter(trip -> trip.getXmlId().equals("frequency_based_trips_line_4_opp")).findFirst().orElseThrow();
    assertEquals(3.0, oppositeFrequency.getFrequencyPerHour(), Precision.EPSILON_6);
  }


  /** read network, service network and routed services in the given directory */
  private static RoutedServices readRoutedServices(String directory) {
    MacroscopicNetwork network = PlanitNetworkReaderFactory.create(directory).read();
    ServiceNetwork serviceNetwork = PlanitServiceNetworkReaderFactory.create(directory, network).read();
    return PlanitRoutedServicesReaderFactory.create(directory, serviceNetwork).read();
  }

  /** the XML ids of a frequency based trip's leg segments, in the order listed */
  private static java.util.List<String> frequencyLegSegmentIds(RoutedServices routedServices, String tripXmlId) {
    return routedServices.getLayers().getFirst().streamServices()
        .flatMap(service -> service.getTripInfo().getFrequencyBasedTrips().stream())
        .filter(trip -> trip.getXmlId().equals(tripXmlId)).findFirst().orElseThrow()
        .streamLegSegments().map(legSegment -> legSegment.getXmlId()).collect(java.util.stream.Collectors.toList());
  }

  /** a trip whose leg segments are not in the order travelled is rejected, frequency based or scheduled */
  @Test
  public void tripLegSegmentsNotInOrderAreRejected() {
    for (var caseName : java.util.List.of("trip_not_in_order", "schedule_not_in_order")) {
      var directory = Path.of(testCasePath.toString(), "service_network_test", caseName).toString();
      assertThrows(org.goplanit.utils.exceptions.PlanItRunTimeException.class, () -> readRoutedServices(directory),
          caseName);
    }
  }

  /**
   * Writing keeps a trip's leg segments in the order travelled: the leg segment ids z1, a3 would come out as a3, z1
   * if sorted, as the writer did for frequency based trips
   */
  @Test
  public void writingKeepsTripLegSegmentOrder() throws Exception {
    var directory = Path.of(testCasePath.toString(), "service_network_test", "trip_order_ids");
    var routedServices = readRoutedServices(directory.toString());
    assertEquals(java.util.List.of("z1", "a3"), frequencyLegSegmentIds(routedServices, "frequency_based_trips_line_4"));

    var outputDirectory = java.nio.file.Files.createTempDirectory("planit_trip_order");
    try {
      java.nio.file.Files.copy(directory.resolve("network.xml"), outputDirectory.resolve("network.xml"));
      java.nio.file.Files.copy(directory.resolve("service_network.xml"), outputDirectory.resolve("service_network.xml"));
      PlanitRoutedServicesWriterFactory.create(outputDirectory.toString()).write(routedServices);
      IdGenerator.reset();

      var readBack = readRoutedServices(outputDirectory.toString());
      assertEquals(java.util.List.of("z1", "a3"), frequencyLegSegmentIds(readBack, "frequency_based_trips_line_4"));
    } finally {
      try (var files = java.nio.file.Files.walk(outputDirectory)) {
        files.sorted(java.util.Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
      }
    }
  }

}
