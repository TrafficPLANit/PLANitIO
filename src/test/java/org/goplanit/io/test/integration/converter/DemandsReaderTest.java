package org.goplanit.io.test.integration.converter;

import org.goplanit.demands.Demands;
import org.goplanit.io.converter.demands.PlanitDemandsReader;
import org.goplanit.io.converter.demands.PlanitDemandsReaderFactory;
import org.goplanit.io.converter.demands.PlanitDemandsWriterFactory;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.zoning.PlanitZoningReaderFactory;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.userclass.TravellerType;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.id.IdGenerator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the PLANit demands reader on small networks and zonings, each in its own directory under
 * testcases/demands_test
 */
public class DemandsReaderTest {

  /** the logger */
  private static Logger LOGGER = null;

  private static final Path DEMANDS_TEST_PATH = Path.of("src", "test", "resources", "testcases", "demands_test");

  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(DemandsReaderTest.class);
    }
  }

  @AfterEach
  public void resetIds() {
    IdGenerator.reset();
  }

  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
    IdGenerator.reset();
  }

  /** collects the messages logged by the demands reader at the given level while reading */
  private static class MessageCollector extends Handler {
    private final Level level;
    private final List<String> messages = new ArrayList<>();

    MessageCollector(Level level) {
      this.level = level;
    }

    @Override
    public void publish(LogRecord logRecord) {
      if (logRecord.getLevel().equals(level)) {
        messages.add(logRecord.getMessage());
      }
    }

    @Override
    public void flush() {
    }

    @Override
    public void close() {
    }
  }

  /**
   * Read network, zoning and demands in the given test case directory
   *
   * @param testCase directory name under demands_test
   * @param collector to collect the demands reader's log messages with, may be null
   * @return demands read
   */
  private static Demands readDemands(String testCase, MessageCollector collector) {
    var directory = Path.of(DEMANDS_TEST_PATH.toString(), testCase).toString();
    MacroscopicNetwork network = PlanitNetworkReaderFactory.create(directory).read();
    var zoning = PlanitZoningReaderFactory.create(directory, network).read();

    var readerLogger = Logger.getLogger(PlanitDemandsReader.class.getCanonicalName());
    if (collector != null) {
      readerLogger.addHandler(collector);
    }
    try {
      return PlanitDemandsReaderFactory.create(directory, network, zoning).read();
    } finally {
      if (collector != null) {
        readerLogger.removeHandler(collector);
      }
    }
  }

  /**
   * Without user classes, the default user class adopts the network's single mode, whatever its id, and says so in
   * the log
   */
  @Test
  public void defaultUserClassAdoptsSingleMode() {
    var infoMessages = new MessageCollector(Level.INFO);
    var demands = readDemands("default_user_class_single_mode", infoMessages);

    assertEquals(1, demands.userClasses.size());
    var userClass = demands.userClasses.getFirst();
    assertEquals("Default", userClass.getName());
    assertEquals("1", userClass.getXmlId());
    assertEquals("car", userClass.getMode().getXmlId());

    var timePeriod = demands.timePeriods.getFirst();
    assertEquals(1, demands.getRegisteredModesForTimePeriod(timePeriod).size());
    assertTrue(demands.get(userClass.getMode(), timePeriod) != null, "demands stored for mode car");

    assertTrue(infoMessages.messages.stream().anyMatch(message -> message.contains("No user class defined")
            && message.contains("car")), "info log names the adopted mode: " + infoMessages.messages);
  }

  /** A user class without a mode adopts the network's single mode, and says so in the log */
  @Test
  public void userClassWithoutModeAdoptsSingleMode() {
    var infoMessages = new MessageCollector(Level.INFO);
    var demands = readDemands("user_class_no_moderef_single_mode", infoMessages);

    assertEquals(1, demands.userClasses.size());
    var userClass = demands.userClasses.getFirst();
    assertEquals("u1", userClass.getXmlId());
    assertEquals("car", userClass.getMode().getXmlId());
    assertTrue(demands.get(userClass.getMode(), demands.timePeriods.getFirst()) != null, "demands stored for car");

    assertTrue(infoMessages.messages.stream().anyMatch(message -> message.contains("User class u1 has no mode")
        && message.contains("car")), "info log names the adopted mode: " + infoMessages.messages);
    /* no traveller types defined: the default one is adopted without an info line */
    assertEquals(TravellerType.DEFAULT_XML_ID, userClass.getTravelerType().getXmlId());
    assertTrue(infoMessages.messages.stream().noneMatch(message -> message.contains("has no traveller type")),
        "no info line for the default traveller type: " + infoMessages.messages);
  }

  /** A user class without a mode is refused when the network has more than one mode */
  @Test
  public void userClassWithoutModeRefusedWithTwoModes() {
    var exception = assertThrows(PlanItRunTimeException.class,
        () -> readDemands("user_class_no_moderef_two_modes", null));
    Throwable cause = exception;
    while (cause.getCause() != null) {
      cause = cause.getCause();
    }
    assertTrue(cause.getMessage().contains("User class u1 has no mode specified, but more than one mode possible"),
        cause.getMessage());
  }

  /**
   * A user class without a traveller type adopts the single traveller type defined, says so in the log, and the
   * demands can be written back
   */
  @Test
  public void userClassWithoutTravellerTypeAdoptsSingleType() throws Exception {
    var infoMessages = new MessageCollector(Level.INFO);
    var directory = Path.of(DEMANDS_TEST_PATH.toString(), "user_class_no_travellertyperef_single_type");
    MacroscopicNetwork network = PlanitNetworkReaderFactory.create(directory.toString()).read();
    var zoning = PlanitZoningReaderFactory.create(directory.toString(), network).read();
    var readerLogger = Logger.getLogger(PlanitDemandsReader.class.getCanonicalName());
    readerLogger.addHandler(infoMessages);
    Demands demands;
    try {
      demands = PlanitDemandsReaderFactory.create(directory.toString(), network, zoning).read();
    } finally {
      readerLogger.removeHandler(infoMessages);
    }

    var userClass = demands.userClasses.getFirst();
    assertEquals("u1", userClass.getXmlId());
    assertTrue(userClass.getTravelerType() != null, "user class has a traveller type");
    assertEquals("commuter", userClass.getTravelerType().getXmlId());
    assertTrue(infoMessages.messages.stream().anyMatch(message -> message.contains("User class u1 has no traveller type")
        && message.contains("commuter")), "info log names the adopted traveller type: " + infoMessages.messages);

    var outputDirectory = Files.createTempDirectory("planit_demands_traveller_type");
    try {
      PlanitDemandsWriterFactory.create(outputDirectory.toString(), zoning).write(demands);
      assertTrue(Files.exists(outputDirectory.resolve("demands.xml")), "demands written");
    } finally {
      try (var files = Files.walk(outputDirectory)) {
        files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
      }
    }
  }

  /** A user class without a traveller type is refused when more than one traveller type is defined */
  @Test
  public void userClassWithoutTravellerTypeRefusedWithTwoTypes() {
    var exception = assertThrows(PlanItRunTimeException.class,
        () -> readDemands("user_class_no_travellertyperef_two_types", null));
    Throwable cause = exception;
    while (cause.getCause() != null) {
      cause = cause.getCause();
    }
    assertTrue(cause.getMessage().contains("User class u1 has no traveller type specified, but more than one " +
        "traveller type possible"), cause.getMessage());
  }

  /**
   * Read the test case's demands for its single time period and mode, as values by origin and destination zone XML
   * id, written as "origin>destination", leaving out zero values
   *
   * @param testCase directory name under demands_test
   * @return non-zero demand values
   */
  private static java.util.Map<String, Double> readNonZeroOdValues(String testCase) {
    var directory = Path.of(DEMANDS_TEST_PATH.toString(), testCase).toString();
    MacroscopicNetwork network = PlanitNetworkReaderFactory.create(directory).read();
    var zoning = PlanitZoningReaderFactory.create(directory, network).read();
    var demands = PlanitDemandsReaderFactory.create(directory, network, zoning).read();

    var timePeriod = demands.timePeriods.getFirst();
    var odDemands = demands.get(demands.userClasses.getFirst().getMode(), timePeriod);
    var values = new java.util.TreeMap<String, Double>();
    for (var origin : zoning.getOdZones()) {
      for (var destination : zoning.getOdZones()) {
        double value = odDemands.getValue(origin, destination);
        if (value != 0) {
          values.put(origin.getXmlId() + ">" + destination.getXmlId(), value);
        }
      }
    }
    return values;
  }

  /** the deepest cause's message of a failure to read the test case's demands */
  private static String readFailureMessage(String testCase) {
    var exception = assertThrows(PlanItRunTimeException.class, () -> readDemands(testCase, null));
    Throwable cause = exception;
    while (cause.getCause() != null) {
      cause = cause.getCause();
    }
    return cause.getMessage();
  }

  /** A cell-by-cell matrix without refs takes the OD zones in the order the zoning lists them */
  @Test
  public void cellByCellMatrixWithoutRefsFollowsZoningOrder() {
    assertEquals(java.util.Map.of("a>b", 1.0, "a>c", 2.0, "b>a", 3.0, "b>c", 4.0, "c>a", 5.0, "c>b", 6.0),
        readNonZeroOdValues("cell_by_cell_no_refs"));
  }

  /** A cell-by-cell matrix with refs can list zones in any order and leave cells out */
  @Test
  public void cellByCellMatrixWithRefsInAnyOrder() {
    assertEquals(java.util.Map.of("a>b", 1.0, "a>c", 2.0, "c>a", 5.0, "c>b", 6.0),
        readNonZeroOdValues("cell_by_cell_refs_any_order"));
  }

  /**
   * A cell-by-cell matrix is refused when a ref names no zone, when rows with and without refs are mixed, and when
   * a matrix without refs does not have a row for each zone
   */
  @Test
  public void cellByCellMatrixRefusedWhenRefsDoNotIdentifyZones() {
    var message = readFailureMessage("cell_by_cell_unknown_ref");
    assertTrue(message.contains("destination ref x names no OD zone") && message.contains("am"), message);

    message = readFailureMessage("cell_by_cell_mixed_refs");
    assertTrue(message.contains("either every <o> has a ref or none has"), message);

    message = readFailureMessage("cell_by_cell_no_refs_row_missing");
    assertTrue(message.contains("2 <o> elements without ref") && message.contains("3 OD zones"), message);
  }

  /** A row matrix without refs takes rows and columns in the order the zoning lists the OD zones */
  @Test
  public void rowMatrixWithoutRefsFollowsZoningOrder() {
    assertEquals(java.util.Map.of("a>b", 1.0, "a>c", 2.0, "b>a", 3.0, "b>c", 4.0, "c>a", 5.0, "c>b", 6.0),
        readNonZeroOdValues("row_no_refs"));
  }

  /** A row matrix's columns follow the zoning's order, whatever order the rows are listed in */
  @Test
  public void rowMatrixColumnsFollowZoningOrder() {
    assertEquals(java.util.Map.of("a>b", 1.0, "a>c", 2.0, "b>a", 3.0, "b>c", 4.0, "c>a", 5.0, "c>b", 6.0),
        readNonZeroOdValues("row_refs_other_order"));
  }

  /** A zone without a row in a row matrix has no demand from it */
  @Test
  public void rowMatrixRowLeftOutIsZero() {
    assertEquals(java.util.Map.of("a>b", 1.0, "a>c", 2.0, "c>a", 5.0, "c>b", 6.0),
        readNonZeroOdValues("row_missing_row"));
  }

  /**
   * A row matrix is refused when a row has another number of values than there are OD zones, when rows with and
   * without refs are mixed, and when a ref names no zone
   */
  @Test
  public void rowMatrixRefusedWhenRowsDoNotIdentifyZones() {
    var message = readFailureMessage("row_wrong_count");
    assertTrue(message.contains("row of origin b has 2 values") && message.contains("3 OD zones"), message);

    message = readFailureMessage("row_mixed_refs");
    assertTrue(message.contains("either every <odrow> has a ref or none has"), message);

    message = readFailureMessage("row_unknown_ref");
    assertTrue(message.contains("origin ref x names no OD zone") && message.contains("am"), message);
  }
}
