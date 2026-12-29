package org.goplanit.io.test.integration.converter;

import org.goplanit.demands.Demands;
import org.goplanit.io.converter.demands.PlanitDemandsReader;
import org.goplanit.io.converter.demands.PlanitDemandsReaderFactory;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.zoning.PlanitZoningReaderFactory;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.id.IdGenerator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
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
}
