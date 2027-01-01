package org.goplanit.io.test.integration.converter;

import org.goplanit.demands.discrete.DiscreteDemands;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.demands.discrete.household.Household;
import org.goplanit.demands.discrete.person.EmploymentStatus;
import org.goplanit.demands.discrete.person.Person;
import org.goplanit.demands.discrete.person.Sex;
import org.goplanit.demands.discrete.person.StudyStatus;
import org.goplanit.demands.discrete.tour.ParticipantTour;
import org.goplanit.demands.discrete.tour.TourParticipantRole;
import org.goplanit.demands.discrete.tour.TourImpl;
import org.goplanit.demands.discrete.trip.Trip;
import org.goplanit.demands.discrete.trip.TripImpl;
import org.goplanit.demands.discrete.util.DirectionBound;
import org.goplanit.io.converter.demands.PlanitDiscreteDemandsReaderFactory;
import org.goplanit.io.converter.demands.PlanitDiscreteDemandsWriterFactory;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriterFactory;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.zoning.PlanitZoningReaderFactory;
import org.goplanit.io.test.integration.TestBase;
import org.goplanit.io.xml.util.XmlEnumConversionUtil;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.utils.geo.PlanitJtsCrsUtils;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.id.IdMapperType;
import org.goplanit.utils.mode.PredefinedModeType;
import org.goplanit.zoning.Zoning;
import org.goplanit.zoning.ZoningModifierUtils;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.xmlunit.builder.Input;
import org.xmlunit.matchers.CompareMatcher;

import java.nio.file.Path;
import org.goplanit.xml.utils.JAXBUtils;
import java.nio.file.Files;
import java.io.File;
import java.time.Duration;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.logging.Logger;

import static org.goplanit.io.test.util.PlanItIOTestHelper.deleteFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * JUnit test cases for converting discrete demands to PLANit XML
 *
 * @author markr
 *
 */
public class SimpleDiscreteDemandReaderWriterTest extends TestBase {

  /**
   * the logger
   */
  private static Logger LOGGER = null;

  private static final String PURPOSE_WORK = "work";
  private static final String PURPOSE_SHOPPING = "shopping";
  private static final String PURPOSE_GYM = "gym";

  /**
   * Network with the modes the discrete demands of these tests use
   *
   * @return network
   */
  private static MacroscopicNetwork createNetwork() {
    var network = new MacroscopicNetwork(IdGroupingToken.collectGlobalToken());
    network.getModes().getFactory().registerNew(PredefinedModeType.CAR);
    network.getModes().getFactory().registerNew(PredefinedModeType.BUS);
    network.getModes().getFactory().registerNew(PredefinedModeType.TRAIN);
    network.getModes().getFactory().registerNew(PredefinedModeType.PEDESTRIAN);
    network.getTransportLayers().getFactory().registerNew(network.getModes());
    return network;
  }

  /**
   * Zoning with the five zones the discrete demands of these tests use, their XML ids equal to their ids so the
   * reader can find them
   *
   * @param network the zoning belongs to
   * @return zoning
   */
  private static Zoning createZoning(MacroscopicNetwork network) {
    var zoning = new Zoning(network.getIdGroupingToken(), network.getNetworkGroupingTokenId());
    for (int index = 0; index < 5; ++index) {
      zoning.getOdZones().getFactory().registerNew();
    }
    ZoningModifierUtils.updateAndSyncManagedIdEntitiesContainerXmlIdsToIds(zoning);
    return zoning;
  }

  /**
   * Assert that none of the person's age, sex, employment status, study status and car licence is known
   *
   * @param person to check
   */
  private static void assertNoAttributeKnown(Person person) {
    assertNull(person.getAge());
    assertNull(person.getSex());
    assertNull(person.getEmploymentStatus());
    assertNull(person.getStudyStatus());
    assertNull(person.getCarLicence());
  }

  /**
   * Assert that neither the household's number of cars nor its yearly income is known
   *
   * @param household to check
   */
  private static void assertNoAttributeKnown(Household household) {
    assertNull(household.getNumberOfCars());
    assertNull(household.getYearlyIncome());
  }

  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(SimpleDiscreteDemandReaderWriterTest.class);
    }
  }

  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
  }

  /**
   * run garbage collection after each test as it apparently is not triggered properly within
   * Eclipse (or takes too long before being triggered)
   */
  @AfterEach
  public void afterTest() {
    IdGenerator.reset();
    System.gc();
  }


  /**
   * Construct a minimal PLANit network and zoning in memory, then a discrete demands setup in memory, and persist it
   * as PLANit xml
   */
  @Test
  public void testMemoryModelToPlanitXml() {

    final Path PLANIT_OUTPUT_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test");
    final Path PLANIT_REF_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "reference");

    try {

      var network = createNetwork();
      var carMode = network.getModes().get(PredefinedModeType.CAR);
      var busMode = network.getModes().get(PredefinedModeType.BUS);
      var trainMode = network.getModes().get(PredefinedModeType.TRAIN);
      var walkMode = network.getModes().get(PredefinedModeType.PEDESTRIAN);

      var zoning = new Zoning(network.getIdGroupingToken(), network.getNetworkGroupingTokenId());
      var zone0 = zoning.getOdZones().getFactory().registerNew();
      var zone1 = zoning.getOdZones().getFactory().registerNew();
      var zone2 = zoning.getOdZones().getFactory().registerNew();
      var zone3 = zoning.getOdZones().getFactory().registerNew();
      var zone4 = zoning.getOdZones().getFactory().registerNew();

      var discreteDemands = new DiscreteDemands(network.getIdGroupingToken());

      // P0: (as a worked example)
      //      HOME (zone0)
      //          |
      //          +-- Trip OUTBOUND [car] 08:00
      //          |
      //          +-- TOUR: WORK
      //          |    zone0 -> zone1
      //          |    08:00 - 17:30
      //          |
      // |    WORK activity @ zone1
      // |    |
      // |    +-- Trip OUTBOUND [walk] 12:30
      //          |    |
      // |    +-- SUBTOUR: GYM
      //          |    |    zone1 -> zone2 -> zone1
      //          |    |    12:30 - 13:30
      //          |    |
      // |    +-- Trip INBOUND [walk] 13:10
      //          |    |
      // |    +-- Resume WORK activity @ zone1
      // |
      //      +-- Trip INBOUND [car] 17:00
      //          |
      //          HOME (zone0)
      //          |
      //          +-- Trip OUTBOUND [walk] 18:00 - SHOPPING1
      //          |
      //          +-- Trip OUTBOUND [walk] 18:30 - SHOPPING2
      //          |
      //          +-- TOUR: SHOPPING
      //          |    zone1 -> zone3
      //          |    18:00 - 20:30
      //          |
      //          +-- Trip INBOUND [walk] 20:20
      //          |
      //          END

      // time period
      discreteDemands.getTimePeriods().getFactory().registerNew(
          "all day", 0, 24 * 3600);

      // 2 households
      var household0 = discreteDemands.getHouseholds().getFactory().registerNew();
      household0.setZone(zone0);
      var household1 = discreteDemands.getHouseholds().getFactory().registerNew();
      household1.setZone(zone2);

      // 4 people, 2:2 split across households
      var person0 = discreteDemands.getPersons().getFactory().registerNew(household0);
      var person1 = discreteDemands.getPersons().getFactory().registerNew(household0);
      var person2 = discreteDemands.getPersons().getFactory().registerNew(household1);
      var person3 = discreteDemands.getPersons().getFactory().registerNew(household1);
      discreteDemands.getPersons().forEach(p -> p.setInitialPurpose("home"));

      // each person has a schedule with one or more (sequential) tours which in turn may contain nested tours
      // each tour origin == tour id, destination == tour id + 1
      boolean addToSchedule = true;
      var tour0_p0 = discreteDemands.getTours().getFactory().registerNew(
          person0, zone0, zone1, LocalTime.of(8, 0), LocalTime.of(17, 30), addToSchedule);
      tour0_p0.setPurpose(PURPOSE_WORK);
      var tour1_p1 = discreteDemands.getTours().getFactory().registerNew(
          person1, zone0, zone2, LocalTime.of(8, 0), LocalTime.of(17, 30), addToSchedule);
      tour1_p1.setPurpose(PURPOSE_WORK);
      var tour2_p2 = discreteDemands.getTours().getFactory().registerNew(
          person2, zone2, zone3, LocalTime.of(10, 0), LocalTime.of(13, 0), addToSchedule);
      tour2_p2.setPurpose(PURPOSE_SHOPPING);

      // household1 shops together: person3 joins person2's shopping tour rather than making one of their own. The
      // tour and its trips are shared, only the participation is person3's own
      person3.getSchedule().add(tour2_p2.addParticipant(person3, TourParticipantRole.ACCOMPANYING));

      var tour3_p3 = discreteDemands.getTours().getFactory().registerNew(
          person3, zone2, zone4, LocalTime.of(15, 0), LocalTime.of(16, 0), addToSchedule);
      tour3_p3.setPurpose(PURPOSE_GYM);

      // outbound trips of main tour - always starting point
      var tour0_outboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour0_p0, DirectionBound.OUTBOUND, addToSchedule);
      tour0_outboundTrip.setMode(carMode);
      tour0_outboundTrip.syncStartTimeToTourStartTime();
      var tour1_outboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour1_p1, DirectionBound.OUTBOUND, addToSchedule);
      tour1_outboundTrip.setMode(trainMode);
      tour1_outboundTrip.syncStartTimeToTourStartTime();
      var tour2_outboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour2_p2, DirectionBound.OUTBOUND, addToSchedule);
      tour2_outboundTrip.setMode(busMode);
      tour2_outboundTrip.syncStartTimeToTourStartTime();
      var tour3_outboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour3_p3, DirectionBound.OUTBOUND, addToSchedule);
      tour3_outboundTrip.setMode(walkMode);
      tour3_outboundTrip.syncStartTimeToTourStartTime();

      // for tour0: add a sub-tour (so nested at destination of original tour)
      var tour0_subtour0_p0 = discreteDemands.getTours().getFactory().registerNew(
          tour0_p0, tour0_p0.getDestination(), zone2,
          LocalTime.of(12, 30), LocalTime.of(13, 30), addToSchedule);
      tour0_subtour0_p0.setPurpose(PURPOSE_GYM);
      //  with inbound + outbound trip for subtour
      {
        var tour0_subtour0_outbound = discreteDemands.getTrips().getFactory().registerNew(
            tour0_subtour0_p0, DirectionBound.OUTBOUND, addToSchedule);
        tour0_subtour0_outbound.setMode(walkMode);
        tour0_subtour0_outbound.syncStartTimeToTourStartTime();
        var tour0_subtour0_inbound = discreteDemands.getTrips().getFactory().registerNew(
            tour0_subtour0_p0, DirectionBound.INBOUND, addToSchedule);
        tour0_subtour0_inbound.setMode(walkMode);
        tour0_subtour0_inbound.syncStartTimeToTourEndWithNegativeOffset(Duration.of(20, ChronoUnit.MINUTES));
      }

      // inbound trips of main tour - back to origin
      var tour0_inboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour0_p0, DirectionBound.INBOUND, addToSchedule);
      tour0_inboundTrip.setMode(carMode);
      tour0_inboundTrip.syncStartTimeToTourEndWithNegativeOffset(Duration.of(30, ChronoUnit.MINUTES));
      var tour1_inboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour1_p1, DirectionBound.INBOUND, addToSchedule);
      tour1_inboundTrip.setMode(trainMode);
      tour1_inboundTrip.syncStartTimeToTourEndWithNegativeOffset(Duration.of(45, ChronoUnit.MINUTES));
      var tour2_inboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour2_p2, DirectionBound.INBOUND, addToSchedule);
      tour2_inboundTrip.setMode(walkMode); // walk back, even though we took bus to the destination
      tour2_inboundTrip.syncStartTimeToTourEndWithNegativeOffset(Duration.of(20, ChronoUnit.MINUTES));
      var tour3_inboundTrip = discreteDemands.getTrips().getFactory().registerNew(
          tour3_p3, DirectionBound.INBOUND, addToSchedule);
      tour3_inboundTrip.setMode(walkMode);
      tour3_inboundTrip.syncStartTimeToTourEndWithNegativeOffset(Duration.of(20, ChronoUnit.MINUTES));

      // for tour0: add another sequential tour (so placed AFTER returning at origin from original tour)
      var tour_after_tour0_p0 = discreteDemands.getTours().getFactory().registerNew(
          person0, tour0_p0.getDestination(), zone3,
          LocalTime.of(18, 0), LocalTime.of(20, 30), addToSchedule);
      tour_after_tour0_p0.setPurpose(PURPOSE_SHOPPING);
      //  with 2xinbound + 1xoutbound trip for this next tour
      {
        // outbound trip 0: tour origin -> zone4
        var tour_after_tour0_outbound0 = discreteDemands.getTrips().getFactory().registerNew(
            tour_after_tour0_p0, DirectionBound.OUTBOUND, addToSchedule);
        tour_after_tour0_outbound0.setMode(walkMode);
        tour_after_tour0_outbound0.syncStartTimeToTourStartTime();
        tour_after_tour0_outbound0.setDestination(zone4);
        tour_after_tour0_outbound0.setPurpose("shopping1");
        // outbound trip 1: zone4 -> tour destination
        var tour_after_tour0_outbound1 = discreteDemands.getTrips().getFactory().registerNew(
            tour_after_tour0_p0, DirectionBound.OUTBOUND, addToSchedule);
        tour_after_tour0_outbound1.setMode(walkMode);
        tour_after_tour0_outbound1.setStartTime(LocalTime.of(18,30));
        tour_after_tour0_outbound1.setOrigin(zone4);
        tour_after_tour0_outbound1.setPurpose("shopping2");
        var tour_after_tour0_inbound = discreteDemands.getTrips().getFactory().registerNew(
            tour_after_tour0_p0, DirectionBound.INBOUND, addToSchedule);
        tour_after_tour0_inbound.setMode(walkMode);
        tour_after_tour0_inbound.syncStartTimeToTourEndWithNegativeOffset(Duration.of(10, ChronoUnit.MINUTES));
      }

      var writer =
          PlanitDiscreteDemandsWriterFactory.create(PLANIT_OUTPUT_DIR.toAbsolutePath().toString(), network, zoning);
      writer.setIdMapperType(IdMapperType.ID);
      // convert
      writer.write(discreteDemands);

      String theOutputFile = Path.of(PLANIT_OUTPUT_DIR.toString(), "discrete_demands.xml").toString();
      String theRefFile =Path.of(PLANIT_REF_DIR.toString(),"discrete_demands.xml").toString();
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(theOutputFile),
          CompareMatcher.isSimilarTo(Input.fromFile(theRefFile)));

      /* the file written conforms to the schema, a tour's start and end time included */
      JAXBUtils.validateXml(new File(theOutputFile), discreteDemandsSchema());

      deleteFile(theOutputFile);
    } catch (final Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }

  /**
   * Read a reference PLANit XML discrete demands setup and assert that the properties of the memory model read match
   * the model specifications.
   */
  @Test
  public void testPlanitXmlToMemoryModel() {

    // we use the same setup as the one we wrote to disk above, so we can use its reference to parse.
    final Path PLANIT_REF_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "reference");

    try {
      var network = createNetwork();
      var zoning = createZoning(network);

      var demandsReader = PlanitDiscreteDemandsReaderFactory.create(
          PLANIT_REF_DIR.toAbsolutePath().toString(), network, zoning);
      var discreteDemands = (DiscreteDemands) demandsReader.read();

      // --- DOMAIN MODEL VERIFICATION ASSERTIONS ---

      // Time Periods Assertion
      var timePeriods = discreteDemands.getTimePeriods();
      assertEquals(1, timePeriods.size(), "Should have exactly 1 global time period registered.");
      var globalPeriod = timePeriods.getFirst();
      assertNotNull(globalPeriod);
      assertEquals(0, globalPeriod.getStartTimeSeconds());
      assertEquals(24 * 3600, globalPeriod.getDurationSeconds());

      // Households Count & Integrity
      var households = discreteDemands.getHouseholds();
      assertEquals(2, households.size(), "Should parse exactly 2 unique households.");

      // Persons Count & Split Integrity
      var persons = discreteDemands.getPersons();
      assertEquals(4, persons.size(), "Should parse exactly 4 unique individual agents.");

      // Verify each person has initial purpose set to "home"
      persons.forEach(person ->
          assertEquals("home", person.getInitialPurpose(), "Initial purpose must decode to 'home'.")
      );

      // the reference file says nothing about who the persons are, nor about the households' cars and income
      persons.forEach(SimpleDiscreteDemandReaderWriterTest::assertNoAttributeKnown);
      households.forEach(SimpleDiscreteDemandReaderWriterTest::assertNoAttributeKnown);

      // Deep Validation on Agent 0's complex schedule hierarchy (Person 0)
      var person0 = persons.stream()
          .filter(p -> "0".equals(p.getXmlId()))
          .findFirst()
          .orElseThrow(() -> new AssertionError("Person with XML ID 'p0' was not found."));

      // --- SPATIAL MAPPING CHECKS: HOUSEHOLDS ---
      assertNotNull(person0.getHousehold());
      assertNotNull(person0.getHousehold().getZone(), "Household must have a validated spatial anchor.");
      assertEquals("0", person0.getHousehold().getZone().getXmlId(),
          "p0 household must anchor to zone0 mapping exactly.");

      // Tours verification
      var tours = discreteDemands.getTours();
      assertEquals(6, tours.size(),
          "Should find 6 total tours across all agents (4 main tours + 1 sub-tour + 1 sequential tour).");
      // the reference file says nothing about who drives
      tours.forEach(tour -> tour.getParticipantTours().forEach(participation -> assertNull(participation.getDriver())));
      var trips = discreteDemands.getTrips();
      assertEquals(13, trips.size(),
          "Should find 13 total trips across all agents (4*2 main tour trips + 1*2 sub-tour trips + " +
              "1*2 sequential tour trips + 1 extra due to multi-outbound trips for sequential tour trip (shopping)).");

      // Pull main work tour of person 0
      var workTourP0 = tours.stream()
          .filter(t -> "0".equals(t.getXmlId()))
          .findFirst()
          .orElseThrow(() -> new AssertionError("Tour 'tour0_p0' was not registered."));

      // Verify Tour 1 Mode Mapping (Train)
      var workTourP1 = tours.stream()
          .filter(t -> "1".equals(t.getXmlId()))
          .findFirst()
          .orElseThrow();
      assertTrue(workTourP1.hasSchedule(), "Expected Tour 1 to have a schedule");
      var p1Outbound = (Trip) workTourP1.getSchedule().get(0);
      assertEquals(PredefinedModeType.TRAIN, p1Outbound.getMode().getPredefinedModeType(),
          "Tour 1 outbound trip should map exactly to TRAIN.");

      // Verify Tour 2 Mode Mapping (Bus to Destination, Walk Back)
      var shoppingTourP2 = tours.stream()
          .filter(t -> "2".equals(t.getXmlId()))
          .findFirst()
          .orElseThrow();
      var p2Outbound = (Trip) shoppingTourP2.getSchedule().get(0);
      var p2Inbound = (Trip) shoppingTourP2.getSchedule().get(1);
      assertEquals(PredefinedModeType.BUS, p2Outbound.getMode().getPredefinedModeType(),
          "Tour 2 outbound trip should map exactly to BUS.");
      assertEquals(PredefinedModeType.PEDESTRIAN, p2Inbound.getMode().getPredefinedModeType(),
          "Tour 2 inbound trip should map exactly to PEDESTRIAN (walk back).");

      // --- JOINT TOUR: household1 shops together, so tour 2 is shared by person2 and person3 ---
      var person2 = persons.stream().filter(p -> "2".equals(p.getXmlId())).findFirst().orElseThrow();
      var person3 = persons.stream().filter(p -> "3".equals(p.getXmlId())).findFirst().orElseThrow();

      assertTrue(shoppingTourP2.hasMultipleParticipants(), "Shopping tour should be shared by two persons.");
      assertEquals(2, shoppingTourP2.getParticipantTours().size(), "Shopping tour should hold two participations.");
      assertEquals(person2, shoppingTourP2.getPrimaryParticipant(),
          "The shopping tour should still belong to person2, the accompanying reference must not take it over.");
      assertTrue(shoppingTourP2.getParticipants().containsAll(java.util.List.of(person2, person3)),
          "Both household members should participate in the shopping tour.");

      // person2 keeps a single, primary participation
      assertEquals(1, person2.getSchedule().size(), "Person2 schedule should hold one participation.");
      assertTrue(((ParticipantTour) person2.getSchedule().get(0)).isPrimary(),
          "Person2 should be the primary participant of their own tour.");

      // person3 accompanies on the shopping tour first, then makes their own gym tour
      assertEquals(2, person3.getSchedule().size(), "Person3 schedule should hold two participations.");
      var person3Shopping = (ParticipantTour) person3.getSchedule().get(0);
      assertEquals(shoppingTourP2, person3Shopping.getTour(), "Person3's first entry should be the shared tour.");
      assertFalse(person3Shopping.isPrimary(), "Person3 only accompanies on the shopping tour.");
      assertEquals(TourParticipantRole.ACCOMPANYING, person3Shopping.getRole(), "Role did not survive the round trip.");
      assertTrue(((ParticipantTour) person3.getSchedule().get(1)).isPrimary(),
          "Person3's own gym tour should be primary.");

      assertEquals(PURPOSE_WORK, workTourP0.getPurpose());
      assertEquals(LocalTime.of(8, 0), workTourP0.getStartTime());
      assertEquals(LocalTime.of(17, 30), workTourP0.getEndTime());

      // --- SPATIAL MAPPING CHECKS: TOURS ---
      assertNotNull(workTourP0.getOrigin(), "Tour origin zone link cannot be null.");
      assertNotNull(workTourP0.getDestination(), "Tour destination zone link cannot be null.");
      assertEquals("0", workTourP0.getOrigin().getXmlId(), "Tour origin must map to zone0.");
      assertEquals("1", workTourP0.getDestination().getXmlId(), "Tour destination must map to zone1.");
      assertEquals(0, workTourP0.getOrigin().getId(), "Tour origin must map to zone0.");
      assertEquals(1, workTourP0.getDestination().getId(), "Tour destination must map to zone1.");

      // Verify Schedule Reconstruction Chronology for Person 0
      var scheduleP0 = workTourP0.getSchedule();
      assertNotNull(scheduleP0, "Tour schedule must be reassembled and populated.");
      assertEquals(3, scheduleP0.size(),
          "The work tour schedule for p0 should possess 3 chronological segments.");

      var firstSegment = scheduleP0.get(0);
      assertTrue(firstSegment instanceof TripImpl, "First segment must be a Trip.");
      var outboundTrip = (Trip) firstSegment;
      assertEquals(DirectionBound.OUTBOUND, outboundTrip.getDirection());
      assertNotNull(outboundTrip.getMode(), "Trip mode should not be null.");
      assertEquals(PredefinedModeType.CAR, outboundTrip.getMode().getPredefinedModeType(),
          "Outbound trip should map exactly to CAR mode.");

      var secondSegment = scheduleP0.get(1);
      assertTrue(secondSegment instanceof ParticipantTour,
          "Second segment must be a participation in the nested sub-tour.");
      var subTourParticipation = (ParticipantTour) secondSegment;
      assertTrue(subTourParticipation.isPrimary(), "Sub-tour participation should be primary.");
      var subTour = subTourParticipation.getTour();
      assertEquals(PURPOSE_GYM, subTour.getPurpose());
      assertEquals(workTourP0, subTour.getParentTour(),
          "The sub-tour's parent tour link must be wired up correctly.");

      // Verify sub-tour's internal trips and their modes (Walk)
      var subTourSchedule = subTour.getSchedule();
      assertEquals(2, subTourSchedule.size(),
          "Sub-tour schedule should contain 2 trips (outbound + inbound).");

      var subTourOutbound = (Trip) subTourSchedule.get(0);
      assertEquals(PredefinedModeType.PEDESTRIAN, subTourOutbound.getMode().getPredefinedModeType(),
          "Sub-tour outbound trip should be a WALK/PEDESTRIAN mode.");

      var subTourInbound = (Trip) subTourSchedule.get(1);
      assertEquals(PredefinedModeType.PEDESTRIAN, subTourInbound.getMode().getPredefinedModeType(),
          "Sub-tour inbound trip should be a WALK/PEDESTRIAN mode.");

      var thirdSegment = scheduleP0.get(2);
      assertTrue(thirdSegment instanceof TripImpl, "Third segment must be a Trip.");
      var inboundTrip = (Trip) thirdSegment;
      assertEquals(DirectionBound.INBOUND, inboundTrip.getDirection());
      assertNotNull(inboundTrip.getMode(), "Inbound trip mode should not be null.");
      assertEquals(PredefinedModeType.CAR, inboundTrip.getMode().getPredefinedModeType(),
          "Inbound trip back home should map exactly to CAR mode.");

    } catch (final Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }

  /**
   * The reference discrete demands read on a zoning reader, which reads the zoning and the network it is on when
   * reading starts, map onto that zoning as they do onto one given in code: the network and zoning of the other cases
   * written as PLANit files and read back through PLANit's zoning reader
   */
  @Test
  public void testPlanitXmlToMemoryModelOnAZoningReader(@TempDir Path planitDir) {
    final Path PLANIT_REF_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "reference");

    var network = createNetwork();
    var zoning = createZoning(network);
    // the writer needs a coordinate reference system, which the network and zoning made in memory leave out
    network.setCoordinateReferenceSystem(PlanitJtsCrsUtils.CARTESIANCRS);
    zoning.setCoordinateReferenceSystem(PlanitJtsCrsUtils.CARTESIANCRS);
    var writer = PlanitIntermodalWriterFactory.create(planitDir.toString());
    writer.getSettings().getZoningSettings().setRemoveDanglingZones(false);
    writer.write(network, zoning);
    // the network and zoning read back get the ids of a fresh read, as the other cases' do
    IdGenerator.reset();

    var zoningReader = PlanitZoningReaderFactory.create(PlanitNetworkReaderFactory.create(planitDir.toString()));
    zoningReader.getSettings().setInputSource(planitDir.toString());
    var demandsReader = PlanitDiscreteDemandsReaderFactory.create(zoningReader);
    demandsReader.getSettings().setInputSource(PLANIT_REF_DIR.toAbsolutePath().toString());
    var discreteDemands = (DiscreteDemands) demandsReader.read();

    assertEquals(1, discreteDemands.getTimePeriods().size());
    assertEquals(2, discreteDemands.getHouseholds().size());
    assertEquals(4, discreteDemands.getPersons().size());
    assertEquals(6, discreteDemands.getTours().size());
    assertEquals(13, discreteDemands.getTrips().size());
    var workTourP0 = discreteDemands.getTours().stream()
        .filter(tour -> "0".equals(tour.getXmlId()))
        .findFirst()
        .orElseThrow();
    assertEquals("0", workTourP0.getOrigin().getXmlId());
    assertEquals("1", workTourP0.getDestination().getXmlId());
    assertSame(zoningReader.getReferenceNetwork(), demandsReader.getReferenceNetwork());
  }

  /**
   * Whether a person drives survives writing and reading back, on a person's schedule (tourref) and on a tour's
   * schedule (subtour): true and false where known, and not known where it is not
   */
  @Test
  public void testDriverValuesSurviveRoundTrip() {
    final Path PLANIT_OUTPUT_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test");
    final Path PLANIT_REF_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "reference");

    try {
      var network = createNetwork();
      var zoning = createZoning(network);
      var discreteDemands = (DiscreteDemands) PlanitDiscreteDemandsReaderFactory.create(
          PLANIT_REF_DIR.toAbsolutePath().toString(), network, zoning).read();

      // household1 shops together and person3 drives; person0 drives on their gym sub tour; the rest is not known
      var shoppingTour = discreteDemands.getTours().getByXmlId("2");
      shoppingTour.setDriver(shoppingTour.getParticipantTours().get(1));
      var gymSubTour = discreteDemands.getTours().getByXmlId("4");
      gymSubTour.setDriver(gymSubTour.getPrimaryParticipation());

      var writer = PlanitDiscreteDemandsWriterFactory.create(
          PLANIT_OUTPUT_DIR.toAbsolutePath().toString(), network, zoning);
      writer.setIdMapperType(IdMapperType.XML);
      writer.write(discreteDemands);
      var readBack = (DiscreteDemands) PlanitDiscreteDemandsReaderFactory.create(
          PLANIT_OUTPUT_DIR.toAbsolutePath().toString(), network, zoning).read();

      var readShoppingTour = readBack.getTours().getByXmlId("2");
      assertEquals(Boolean.FALSE, readShoppingTour.getPrimaryParticipation().getDriver());
      assertEquals(Boolean.TRUE, readShoppingTour.getParticipantTours().get(1).getDriver());
      assertEquals(Boolean.TRUE, readBack.getTours().getByXmlId("4").getPrimaryParticipation().getDriver());
      assertNull(readBack.getTours().getByXmlId("0").getPrimaryParticipation().getDriver());

      deleteFile(Path.of(PLANIT_OUTPUT_DIR.toString(), "discrete_demands.xml").toString());
    } catch (final Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }

  /**
   * Who a person is, and a household's cars and yearly income, survive writing and reading back where known; a person
   * and a household without them stay without them
   */
  @Test
  public void testPersonAndHouseholdAttributesSurviveRoundTrip() {
    final Path PLANIT_OUTPUT_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test");
    final Path PLANIT_REF_DIR = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "reference");

    try {
      var network = createNetwork();
      var zoning = createZoning(network);
      var discreteDemands = (DiscreteDemands) PlanitDiscreteDemandsReaderFactory.create(
          PLANIT_REF_DIR.toAbsolutePath().toString(), network, zoning).read();

      // person0 is a 45 year old woman working full-time with a car licence, in household0 with 2 cars; person2 and
      // household1 stay not known
      var person0 = discreteDemands.getPersons().getByXmlId("0");
      person0.setAge(45);
      person0.setSex(Sex.FEMALE);
      person0.setEmploymentStatus(EmploymentStatus.FULL_TIME);
      person0.setStudyStatus(StudyStatus.NOT_STUDYING);
      person0.setCarLicence(true);
      person0.getHousehold().setNumberOfCars(2);
      person0.getHousehold().setYearlyIncome(96024.0);

      var writer = PlanitDiscreteDemandsWriterFactory.create(
          PLANIT_OUTPUT_DIR.toAbsolutePath().toString(), network, zoning);
      writer.setIdMapperType(IdMapperType.XML);
      writer.write(discreteDemands);
      var readBack = (DiscreteDemands) PlanitDiscreteDemandsReaderFactory.create(
          PLANIT_OUTPUT_DIR.toAbsolutePath().toString(), network, zoning).read();

      var readPerson0 = readBack.getPersons().getByXmlId("0");
      assertEquals(Integer.valueOf(45), readPerson0.getAge());
      assertEquals(Sex.FEMALE, readPerson0.getSex());
      assertEquals(EmploymentStatus.FULL_TIME, readPerson0.getEmploymentStatus());
      assertEquals(StudyStatus.NOT_STUDYING, readPerson0.getStudyStatus());
      assertEquals(Boolean.TRUE, readPerson0.getCarLicence());
      assertEquals(Integer.valueOf(2), readPerson0.getHousehold().getNumberOfCars());
      assertEquals(Double.valueOf(96024.0), readPerson0.getHousehold().getYearlyIncome());

      var readPerson2 = readBack.getPersons().getByXmlId("2");
      assertNoAttributeKnown(readPerson2);
      assertNoAttributeKnown(readPerson2.getHousehold());

      deleteFile(Path.of(PLANIT_OUTPUT_DIR.toString(), "discrete_demands.xml").toString());
    } catch (final Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }

  /**
   * Every value of sex, employment status and study status converts to its XML form and back to itself
   */
  @Test
  public void testEveryPersonAttributeValueConvertsToXmlAndBack() {
    for (var sex : Sex.values()) {
      assertEquals(sex, XmlEnumConversionUtil.xmlToPlanit(XmlEnumConversionUtil.planitToXml(sex)));
    }
    for (var employmentStatus : EmploymentStatus.values()) {
      assertEquals(employmentStatus,
          XmlEnumConversionUtil.xmlToPlanit(XmlEnumConversionUtil.planitToXml(employmentStatus)));
    }
    for (var studyStatus : StudyStatus.values()) {
      assertEquals(studyStatus, XmlEnumConversionUtil.xmlToPlanit(XmlEnumConversionUtil.planitToXml(studyStatus)));
    }
  }

  /**
   * A tripref in a person's schedule, removed from the schema as trips that belong to no tour are not yet supported
   * (PLANitIO #62), stops the reading rather than being skipped silently
   */
  @Test
  public void testTripRefInScheduleStopsReading() {
    var network = createNetwork();
    var zoning = createZoning(network);
    var inputDir = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "tripref_in_schedule");
    var reader = PlanitDiscreteDemandsReaderFactory.create(inputDir.toAbsolutePath().toString(), network, zoning);
    var exception = assertThrows(PlanItRunTimeException.class, reader::read);
    var cause = exception.getCause();
    assertNotNull(cause);
    assertTrue(cause.getMessage().contains("Element tripref at line 17 was removed from the schema"), cause.getMessage());
  }

  /**
   * A trip that belongs to no tour, directly in a person's schedule, cannot be written yet (PLANitIO #62): the writer
   * skips it, and writes the person's tours and their trips as usual
   */
  @Test
  public void testTripWithoutTourIsNotWritten() {
    final Path outputDir = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "trip_without_tour");
    try {
      var network = createNetwork();
      var zoning = createZoning(network);
      var carMode = network.getModes().get(PredefinedModeType.CAR);
      var zone0 = zoning.getOdZones().getByXmlId("0");
      var zone1 = zoning.getOdZones().getByXmlId("1");

      var discreteDemands = new DiscreteDemands(network.getIdGroupingToken());
      discreteDemands.getTimePeriods().getFactory().registerNew("all day", 0, 24 * 3600);
      var household = discreteDemands.getHouseholds().getFactory().registerNew();
      household.setZone(zone0);
      var person = discreteDemands.getPersons().getFactory().registerNew(household);

      var tour = discreteDemands.getTours().getFactory().registerNew(
          person, zone0, zone1, LocalTime.of(8, 0), LocalTime.of(17, 0), true);
      tour.setPurpose(PURPOSE_WORK);
      var outbound = discreteDemands.getTrips().getFactory().registerNew(tour, DirectionBound.OUTBOUND, true);
      outbound.setMode(carMode);
      outbound.syncStartTimeToTourStartTime();

      var tripWithoutTour = discreteDemands.getTrips().getFactory().registerNew();
      tripWithoutTour.setMode(carMode);
      tripWithoutTour.setStartTime(LocalTime.of(19, 0));
      person.getSchedule().add(tripWithoutTour);

      var writer = PlanitDiscreteDemandsWriterFactory.create(outputDir.toAbsolutePath().toString(), network, zoning);
      writer.setIdMapperType(IdMapperType.ID);
      writer.write(discreteDemands);

      var readBack = (DiscreteDemands) PlanitDiscreteDemandsReaderFactory.create(
          outputDir.toAbsolutePath().toString(), network, zoning).read();
      assertEquals(1, readBack.getPersons().size());
      assertEquals(1, readBack.getTours().size());
      assertEquals(1, readBack.getTrips().size(), "only the trip of the tour is written");
      var readPerson = readBack.getPersons().iterator().next();
      assertEquals(1, readPerson.getSchedule().size());
      assertTrue(readPerson.getSchedule().get(0) instanceof ParticipantTour);

      deleteFile(Path.of(outputDir.toString(), "discrete_demands.xml").toString());
    } catch (final Exception e) {
      e.printStackTrace();
      LOGGER.severe(e.getMessage());
      fail(e.getMessage());
    }
  }

  /**
   * The v2 discrete demands schema of the PLANit XML generator these tests run with
   *
   * @return location of the schema
   */
  private static String discreteDemandsSchema() {
    var schema = SimpleDiscreteDemandReaderWriterTest.class.getResource("/xsd/v2/discretedemandinput.xsd");
    assertNotNull(schema, "v2 discrete demands schema not on the classpath");
    return schema.toString();
  }

  /**
   * Read the discrete demands in a folder of the discrete demands test cases, on the network and zoning of these tests
   *
   * @param folder of the test case
   * @return discrete demands read
   */
  private static DiscreteDemands readTestCase(String folder) {
    var network = createNetwork();
    var zoning = createZoning(network);
    var inputDir = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", folder);
    return (DiscreteDemands) PlanitDiscreteDemandsReaderFactory.create(
        inputDir.toAbsolutePath().toString(), network, zoning).read();
  }

  /**
   * Assert that nothing a reader skipped is left behind: each household has a zone, each tour has participants, and
   * each trip has a mode and is in the schedule of a tour that is part of the result
   *
   * @param discreteDemands to check
   */
  private static void assertNothingLeftBehind(DiscreteDemands discreteDemands) {
    discreteDemands.getHouseholds().forEach(h -> assertNotNull(h.getZone(), "household without zone"));
    discreteDemands.getTours().forEach(
        t -> assertFalse(t.getParticipantTours().isEmpty(), "tour nobody takes part in " + t.getXmlId()));
    for (var trip : discreteDemands.getTrips()) {
      assertNotNull(trip.getMode(), "trip without mode " + trip.getXmlId());
      assertNotNull(discreteDemands.getTours().get(trip.getTour().getId()), "trip of a removed tour " + trip.getXmlId());
      assertTrue(trip.getTour().getSchedule().contains(trip), "trip not in its tour " + trip.getXmlId());
    }
  }

  /**
   * A household whose zone cannot be found is skipped with its persons (PLANitIO #64): the household does not stay
   * behind, and the tours only its persons took part in are removed with their trips
   */
  @Test
  public void testHouseholdWithUnknownZoneLeavesNothingBehind() {
    var discreteDemands = readTestCase("household_unknown_zone");
    assertEquals(1, discreteDemands.getHouseholds().size());
    assertEquals(2, discreteDemands.getPersons().size());
    assertEquals(4, discreteDemands.getTours().size(), "tours 2 and 3 of the persons skipped are removed");
    assertEquals(9, discreteDemands.getTrips().size());
    assertNothingLeftBehind(discreteDemands);
  }

  /**
   * A tour starting after it ends is skipped, with its trips (PLANitIO #64): it does not stay behind. A tour without
   * its start and end time is refused by the schema already, as the reader requires both
   */
  @Test
  public void testTourWithInvalidOrMissingTimes() throws Exception {
    var discreteDemands = readTestCase("tour_invalid_times");
    assertEquals(4, discreteDemands.getPersons().size());
    assertEquals(5, discreteDemands.getTours().size());
    assertNull(discreteDemands.getTours().getByXmlId("1"));
    assertEquals(11, discreteDemands.getTrips().size());
    assertNothingLeftBehind(discreteDemands);

    var reference = Path.of(TEST_CASE_PATH.toString(), "discrete_demands_test", "reference", "discrete_demands.xml");
    var withoutEndTime = Files.readString(reference).replace(
        "start_time=\"10:00:00\" end_time=\"13:00:00\"", "start_time=\"10:00:00\"");
    var file = Files.createTempFile("discrete_demands_without_end_time", ".xml");
    try {
      Files.writeString(file, withoutEndTime);
      JAXBUtils.validateXml(reference.toFile(), discreteDemandsSchema());
      var exception = assertThrows(Exception.class, () -> JAXBUtils.validateXml(file.toFile(), discreteDemandsSchema()));
      assertTrue(exception.getMessage().contains("end_time"), exception.getMessage());
    } finally {
      Files.deleteIfExists(file);
    }
  }

  /**
   * A trip with a mode the network does not have is skipped, and its tour removed (PLANitIO #64): the trip does not
   * stay behind
   */
  @Test
  public void testTripWithUnknownModeLeavesNothingBehind() {
    var discreteDemands = readTestCase("trip_unknown_mode");
    assertEquals(5, discreteDemands.getTours().size());
    assertNull(discreteDemands.getTours().getByXmlId("1"));
    assertEquals(11, discreteDemands.getTrips().size());
    assertNull(discreteDemands.getTrips().getByXmlId("1"));
    assertNothingLeftBehind(discreteDemands);
  }

  /**
   * A tour no schedule refers to is removed with its trips (PLANitIO #64)
   */
  @Test
  public void testTourInNoScheduleIsRemoved() {
    var discreteDemands = readTestCase("tour_in_no_schedule");
    assertEquals(4, discreteDemands.getPersons().size());
    assertEquals(5, discreteDemands.getTours().size());
    assertNull(discreteDemands.getTours().getByXmlId("3"));
    assertEquals(11, discreteDemands.getTrips().size());
    assertNothingLeftBehind(discreteDemands);
  }

  /**
   * The reference discrete demands leave nothing behind either
   */
  @Test
  public void testReferenceLeavesNothingBehind() {
    var discreteDemands = readTestCase("reference");
    assertEquals(6, discreteDemands.getTours().size());
    assertEquals(13, discreteDemands.getTrips().size());
    assertNothingLeftBehind(discreteDemands);
  }

}
