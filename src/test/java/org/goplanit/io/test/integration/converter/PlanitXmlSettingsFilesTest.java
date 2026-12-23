package org.goplanit.io.test.integration.converter;

import org.goplanit.io.converter.demands.PlanitDemandsReaderSettings;
import org.goplanit.io.converter.demands.PlanitDemandsWriterFactory;
import org.goplanit.io.converter.demands.PlanitDemandsWriterSettings;
import org.goplanit.io.converter.demands.PlanitDiscreteDemandsReaderSettings;
import org.goplanit.io.converter.demands.PlanitDiscreteDemandsWriterSettings;
import org.goplanit.io.converter.intermodal.PlanitIntermodalReaderSettings;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriterSettings;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.network.PlanitNetworkReaderSettings;
import org.goplanit.io.converter.network.PlanitNetworkWriterSettings;
import org.goplanit.io.converter.pricing.PlanitNetworkPricingReaderFactory;
import org.goplanit.io.converter.pricing.PlanitNetworkPricingReaderSettings;
import org.goplanit.io.converter.pricing.PlanitNetworkPricingWriterSettings;
import org.goplanit.io.converter.service.PlanitRoutedServicesReaderSettings;
import org.goplanit.io.converter.service.PlanitRoutedServicesWriterFactory;
import org.goplanit.io.converter.service.PlanitRoutedServicesWriterSettings;
import org.goplanit.io.converter.service.PlanitServiceNetworkReaderSettings;
import org.goplanit.io.converter.service.PlanitServiceNetworkWriterFactory;
import org.goplanit.io.converter.service.PlanitServiceNetworkWriterSettings;
import org.goplanit.io.converter.zoning.PlanitZoningReaderSettings;
import org.goplanit.io.converter.zoning.PlanitZoningWriterFactory;
import org.goplanit.io.converter.zoning.PlanitZoningWriterSettings;
import org.goplanit.io.test.util.PlanItIOTestHelper;
import org.goplanit.logging.Logging;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.misc.FileUtils;
import org.goplanit.utils.settings.SettingsFileContentType;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.YamlWriteSettingsSupport;
import org.goplanit.utils.settings.problem.SettingsProblemKind;
import org.goplanit.utils.test.SettingsYamlAssertionUtils;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the settings files of the PLANit readers and writers: every key read from a file and written out again, the
 * global defaults written out, the readers' files apart from the writers', stacked files, and intermodal files naming
 * the files of their nested settings
 *
 * @author markr
 */
public class PlanitXmlSettingsFilesTest {

  /**
   * One kind of reader or writer settings, with its two files: every key not at its default, a test file, and its full
   * defaults file, shipped in the jar
   *
   * @param <S> the type of the settings
   */
  private static final class SettingsKind<S extends YamlWriteSettingsSupport> {

    /** makes the settings from sources */
    private final Function<List<SettingsSource>, S> fromYaml;

    /** makes the settings at their defaults */
    private final Supplier<S> atDefaults;

    /** resets the settings */
    private final Consumer<S> reset;

    /** the file setting every key to a value other than its default */
    private final Path everyKeyNotDefaultFile;

    /** the full defaults file: every key at its global default */
    private final Path defaultsFile;

    /**
     * Constructor
     *
     * @param fromYaml makes the settings from sources
     * @param atDefaults makes the settings at their defaults
     * @param reset resets the settings
     * @param everyKeyNotDefaultPrefix of the file of every key not at its default in the settings folder
     * @param defaultsName of the full defaults file in the defaults folder, without {@code _defaults.yaml}, such as
     *     {@code reader/planit_io_network_reader}
     */
    private SettingsKind(Function<List<SettingsSource>, S> fromYaml, Supplier<S> atDefaults, Consumer<S> reset,
        String everyKeyNotDefaultPrefix, String defaultsName) {
      this.fromYaml = fromYaml;
      this.atDefaults = atDefaults;
      this.reset = reset;
      this.everyKeyNotDefaultFile = SETTINGS_DIR.resolve(everyKeyNotDefaultPrefix + "_every_key_not_default.yaml");
      this.defaultsFile = DEFAULTS_DIR.resolve(defaultsName + DEFAULTS_FILE_SUFFIX);
    }

    /**
     * Verify that settings made from the file of every key not at its default, then reset, write every key as the
     * settings at their defaults do
     *
     * @param folder to write the files to
     * @throws IOException when a file cannot be written or read
     */
    private void assertResetGivesSettingsAsMadeNew(Path folder) throws IOException {
      SettingsYamlAssertionUtils.assertResetGivesSettingsAsMadeNew(
          fromYaml, reset, everyKeyNotDefaultFile, atDefaults.get(), folder);
    }
  }

  /** the folder of the settings files of each kind, absolute so a relative output directory in them resolves to one */
  private static final Path SETTINGS_DIR = Path.of("src", "test", "resources", "settings").toAbsolutePath();

  /**
   * the folder of the full defaults files shipped in the jar, those of the readers in {@code reader}, those of the
   * writers in {@code writer}
   */
  private static final Path DEFAULTS_DIR =
      Path.of("src", "main", "resources", "settings", "defaults", "converter").toAbsolutePath();

  /** what the name of each full defaults file ends with */
  private static final String DEFAULTS_FILE_SUFFIX = "_defaults.yaml";

  /** a folder holding a network, a zoning, a service network and routed services, each in a file of its own */
  private static final Path CONVERTER_TEST_INPUT =
      Path.of("src", "test", "resources", "testcases", "converter_test", "input");

  /** the network and pricing of the road pricing research note's example */
  private static final Path NETWORK_PRICING_TEST_INPUT =
      Path.of("src", "test", "resources", "testcases", "networkpricing");

  /** the header of reader settings */
  private static final String READER_HEADER = "planitIoReaderSettings: 1\n";

  /** the header of writer settings */
  private static final String WRITER_HEADER = "planitIoWriterSettings: 1\n";

  /**
   * prefix of the file of every key not at its default of every reader, all taking the same keys, every one of them at
   * the top level, so one test file without a section serves each; each reader has a full defaults file of its own
   */
  private static final String READER_FILES = "planit_io_reader";

  /**
   * each kind of reader and writer settings with its files: the readers sharing theirs, each writer with its own, as
   * the file name of each sits in the writer's section
   */
  private static final List<SettingsKind<?>> SETTINGS_KINDS = List.of(
      new SettingsKind<>(PlanitNetworkReaderSettings::createFromYaml,
          PlanitNetworkReaderSettings::new, PlanitNetworkReaderSettings::reset, READER_FILES,
          "reader/planit_io_network_reader"),
      new SettingsKind<>(PlanitZoningReaderSettings::createFromYaml,
          PlanitZoningReaderSettings::new, PlanitZoningReaderSettings::reset, READER_FILES,
          "reader/planit_io_zoning_reader"),
      new SettingsKind<>(PlanitDemandsReaderSettings::createFromYaml,
          PlanitDemandsReaderSettings::new, PlanitDemandsReaderSettings::reset, READER_FILES,
          "reader/planit_io_demands_reader"),
      new SettingsKind<>(PlanitDiscreteDemandsReaderSettings::createFromYaml,
          PlanitDiscreteDemandsReaderSettings::new, PlanitDiscreteDemandsReaderSettings::reset, READER_FILES,
          "reader/planit_io_discrete_demands_reader"),
      new SettingsKind<>(PlanitServiceNetworkReaderSettings::createFromYaml,
          PlanitServiceNetworkReaderSettings::new, PlanitServiceNetworkReaderSettings::reset, READER_FILES,
          "reader/planit_io_service_network_reader"),
      new SettingsKind<>(PlanitRoutedServicesReaderSettings::createFromYaml,
          PlanitRoutedServicesReaderSettings::new, PlanitRoutedServicesReaderSettings::reset, READER_FILES,
          "reader/planit_io_routed_services_reader"),
      new SettingsKind<>(PlanitNetworkPricingReaderSettings::createFromYaml,
          PlanitNetworkPricingReaderSettings::new, PlanitNetworkPricingReaderSettings::reset, READER_FILES,
          "reader/planit_io_network_pricing_reader"),
      new SettingsKind<>(PlanitNetworkWriterSettings::createFromYaml,
          PlanitNetworkWriterSettings::new, PlanitNetworkWriterSettings::reset, "planit_io_network_writer",
          "writer/planit_io_network_writer"),
      new SettingsKind<>(PlanitServiceNetworkWriterSettings::createFromYaml,
          PlanitServiceNetworkWriterSettings::new, PlanitServiceNetworkWriterSettings::reset,
          "planit_io_service_network_writer", "writer/planit_io_service_network_writer"),
      new SettingsKind<>(PlanitDiscreteDemandsWriterSettings::createFromYaml,
          PlanitDiscreteDemandsWriterSettings::new, PlanitDiscreteDemandsWriterSettings::reset,
          "planit_io_discrete_demands_writer", "writer/planit_io_discrete_demands_writer"),
      new SettingsKind<>(PlanitNetworkPricingWriterSettings::createFromYaml,
          PlanitNetworkPricingWriterSettings::new, PlanitNetworkPricingWriterSettings::reset,
          "planit_io_network_pricing_writer", "writer/planit_io_network_pricing_writer"),
      new SettingsKind<>(PlanitZoningWriterSettings::createFromYaml,
          PlanitZoningWriterSettings::new, PlanitZoningWriterSettings::reset, "planit_io_zoning_writer",
          "writer/planit_io_zoning_writer"),
      new SettingsKind<>(PlanitDemandsWriterSettings::createFromYaml,
          PlanitDemandsWriterSettings::new, PlanitDemandsWriterSettings::reset, "planit_io_demands_writer",
          "writer/planit_io_demands_writer"),
      new SettingsKind<>(PlanitRoutedServicesWriterSettings::createFromYaml,
          PlanitRoutedServicesWriterSettings::new, PlanitRoutedServicesWriterSettings::reset,
          "planit_io_routed_services_writer", "writer/planit_io_routed_services_writer"));

  /** the logger, giving the log output PLANit's format */
  private static Logger LOGGER = null;

  /**
   * A file written in the test folder
   *
   * @param relativePath of the file in the test folder
   * @param text of the file, its header included
   * @return the file
   * @throws IOException when the file cannot be written
   */
  private Path writeFile(String relativePath, String text) throws IOException {
    return FileUtils.writeStringCreatingParentDirectories(tempDir.resolve(relativePath), text);
  }

  /**
   * Create the logger once for all tests of the class
   *
   * @throws Exception when the log file cannot be opened
   */
  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(PlanitXmlSettingsFilesTest.class);
    }
  }

  /** Close the logger after all tests of the class */
  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
    IdGenerator.reset();
  }

  /** folder for the test files */
  @TempDir
  public Path tempDir;

  /**
   * For each reader and writer, settings made from the file of every key not at its default write that file again,
   * with every key, with the keys differing from the defaults, and when made again from a file without descriptions
   */
  @Test
  public void fileWrittenAgainBySettingsMadeFromIt() throws IOException {
    for (var kind : SETTINGS_KINDS) {
      SettingsYamlAssertionUtils.assertFileWrittenAgainBySettingsMadeFromIt(
          kind.fromYaml, kind.everyKeyNotDefaultFile, tempDir);
    }
  }

  /**
   * For each reader and writer, the intermodal ones included, the settings at their defaults write their full defaults
   * file, shipped in the jar, as one file, and so do settings made from that file
   */
  @Test
  public void fileWrittenBySettingsAtTheirDefaults() throws IOException {
    for (var kind : SETTINGS_KINDS) {
      SettingsYamlAssertionUtils.assertFileWrittenBySettingsAtTheirDefaults(
          kind.fromYaml, kind.atDefaults.get(), kind.defaultsFile, tempDir);
    }
    SettingsYamlAssertionUtils.assertFileWrittenBySettingsAtTheirDefaults(
        PlanitIntermodalReaderSettings::createFromYaml, new PlanitIntermodalReaderSettings(),
        DEFAULTS_DIR.resolve("reader/planit_io_intermodal_reader_defaults.yaml"), tempDir.resolve("intermodal_reader"));
    SettingsYamlAssertionUtils.assertFileWrittenBySettingsAtTheirDefaults(
        PlanitIntermodalWriterSettings::createFromYaml, new PlanitIntermodalWriterSettings(),
        DEFAULTS_DIR.resolve("writer/planit_io_intermodal_writer_defaults.yaml"), tempDir.resolve("intermodal_writer"));
  }

  /**
   * For each reader and writer, settings made from the file of every key not at its default and then reset write
   * every key as the settings at their defaults do: a reset puts every key back to its default
   */
  @Test
  public void resetGivesSettingsAsMadeNew() throws IOException {
    for (var kind : SETTINGS_KINDS) {
      kind.assertResetGivesSettingsAsMadeNew(tempDir);
    }
  }

  /** A writer's file given to a reader, and a reader's file given to a writer, are one problem each, of its header */
  @Test
  public void readerAndWriterFilesKeptApart() {
    SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_HEADER,
        () -> PlanitNetworkReaderSettings.createFromYaml(
            List.of(SettingsSource.ofText(WRITER_HEADER + "fileName: roads.xml\n"))));

    SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_HEADER,
        () -> PlanitNetworkWriterSettings.createFromYaml(
            List.of(SettingsSource.ofText(READER_HEADER + "syncXmlIdsToIds: true\n"))));
  }

  /** Sources stack in order, the last one giving a key winning */
  @Test
  public void stackedReaderFiles() {
    var settings = PlanitNetworkReaderSettings.createFromYaml(List.of(
        SettingsSource.ofText(READER_HEADER + "syncXmlIdsToIds: true\n"),
        SettingsSource.ofText(READER_HEADER + "syncXmlIdsToIds: false\n")));
    assertFalse(settings.isSyncXmlIdsToIds());
  }

  /**
   * A key of another writer, the zoning writer's here, in the network writer's section is a problem naming the key
   * ("Key of another writer")
   */
  @Test
  public void keyOfAnotherWriterRefused() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> PlanitNetworkWriterSettings.createFromYaml(
            List.of(SettingsSource.ofText(WRITER_HEADER + "network:\n  removeDanglingZones: false\n"))));
    assertEquals("network.removeDanglingZones", problem.getSubject());
  }

  /** The section of another writer is a problem naming the section ("Section of another writer") */
  @Test
  public void sectionOfAnotherWriterRefused() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> PlanitNetworkWriterSettings.createFromYaml(
            List.of(SettingsSource.ofText(WRITER_HEADER + "zoning:\n  removeDanglingZones: false\n"))));
    assertEquals("zoning", problem.getSubject());
  }

  /** A key of a writer's section given at the top level is a problem naming it ("Key of a section at the top level") */
  @Test
  public void keyOfASectionAtTheTopLevelRefused() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> PlanitZoningWriterSettings.createFromYaml(
            List.of(SettingsSource.ofText(WRITER_HEADER + "fileName: zones.xml\n"))));
    assertEquals("fileName", problem.getSubject());
  }

  /**
   * The zoning writer made from a file of its own takes the keys of every writer at the top level and its own in its
   * section ("Zoning writer on its own")
   */
  @Test
  public void zoningWriterOnItsOwn() throws IOException {
    var file = writeFile("run/zoning_writer.yaml",
        WRITER_HEADER + "outputDirectory: out\nzoning:\n  fileName: zones.xml\n  removeDanglingZones: false\n");
    var settings =
        PlanitZoningWriterSettings.createFromYaml(List.of(SettingsSource.ofFile(file)));

    assertEquals(tempDir.resolve("run/out"), Path.of(settings.getOutputDirectory()));
    assertEquals("zones.xml", settings.getFileName());
    assertFalse(settings.isRemoveDanglingZones());
  }

  /**
   * The network pricing reader made from a file of its own reads the pricing file from the folder the file names
   * ("Network pricing reader on its own")
   *
   * @throws IOException when a file cannot be written
   */
  @Test
  public void networkPricingReaderOnItsOwn() throws IOException {
    Files.createDirectories(tempDir.resolve("run/pricing"));
    Files.copy(NETWORK_PRICING_TEST_INPUT.resolve("example").resolve("networkpricing.xml"),
        tempDir.resolve("run/pricing/networkpricing.xml"));
    var file = writeFile("run/pricing_reader.yaml", READER_HEADER + "inputSource: pricing\n");
    var settings = PlanitNetworkPricingReaderSettings.createFromYaml(
        List.of(SettingsSource.ofFile(file)));

    var network = PlanItIOTestHelper.readNetwork(NETWORK_PRICING_TEST_INPUT.resolve("network"));
    var pricing = PlanitNetworkPricingReaderFactory.create(settings, network).read();
    assertEquals("sydney2025", pricing.getXmlId());
    assertEquals(10, pricing.streamSchemes().count());
  }

  /**
   * An intermodal reader file names the files of its nested settings, relative to itself, each of them made from its
   * file as on its own; the nested settings not named keep their defaults
   */
  @Test
  public void intermodalReaderNamingTheFilesOfItsNestedSettings() throws IOException, URISyntaxException {
    writeFile("run/network.yaml", READER_HEADER + "inputSource: planit_osm\n");
    writeFile("run/zoning.yaml", READER_HEADER + "inputSource: planit_gis\n");
    var file = writeFile("run/intermodal.yaml",
        READER_HEADER + "intermodal:\n  network: network.yaml\n  zoning: zoning.yaml\n");

    var settings =
        PlanitIntermodalReaderSettings.createFromYaml(List.of(SettingsSource.ofFile(file)));

    assertEquals(tempDir.resolve("run/planit_osm"),
        Path.of(settings.getNetworkSettings().getInputSource().toURI()));
    assertEquals(tempDir.resolve("run/planit_gis"), Path.of(settings.getZoningSettings().getInputSource().toURI()));
    assertNull(settings.getServiceNetworkSettings().getInputSource());
    assertNull(settings.getRoutedServicesSettings().getInputSource());
  }

  /**
   * An intermodal writer file gives the output folder once, at its top level, for every writer, and the network
   * writer's own keys inline ("Output folder given once, the network inline")
   */
  @Test
  public void outputFolderGivenOnceTheNetworkInline() throws IOException {
    var file = writeFile("run/intermodal.yaml",
        WRITER_HEADER + "outputDirectory: out\nintermodal:\n  network:\n    fileName: roads.xml\n");

    var settings =
        PlanitIntermodalWriterSettings.createFromYaml(List.of(SettingsSource.ofFile(file)));

    assertEquals("roads.xml", settings.getNetworkSettings().getFileName());
    for (var writerSettings : List.of(settings.getNetworkSettings(), settings.getZoningSettings(),
        settings.getServiceNetworkSettings(), settings.getRoutedServicesSettings())) {
      assertEquals(tempDir.resolve("run/out"), Path.of(writerSettings.getOutputDirectory()));
    }
  }

  /** A key of a writer's section at the top level of an intermodal file is a problem naming the key */
  @Test
  public void keyOfNestedSettingsInTheIntermodalFileRefused() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> PlanitIntermodalWriterSettings.createFromYaml(
            List.of(SettingsSource.ofText(WRITER_HEADER + "fileName: roads.xml\n"))));
    assertEquals("fileName", problem.getSubject());
  }

  /**
   * A file named outside the intermodal section is a problem naming the key ("File named outside the intermodal
   * section")
   */
  @Test
  public void fileNamedOutsideTheIntermodalSectionRefused() throws IOException {
    writeFile("run/network.yaml", READER_HEADER + "inputSource: planit_osm\n");
    var file = writeFile("run/intermodal.yaml", READER_HEADER + "network: network.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> PlanitIntermodalReaderSettings.createFromYaml(
            List.of(SettingsSource.ofFile(file))));
    assertEquals("network", problem.getSubject());
  }

  /** A file an intermodal file names that is not there is one problem naming that file, and no settings are made */
  @Test
  public void namedFileMissing() throws IOException {
    var file = writeFile("run/intermodal.yaml", READER_HEADER + "intermodal:\n  zoning: not_there.yaml\n");

    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_NOT_READ,
        () -> PlanitIntermodalReaderSettings.createFromYaml(
            List.of(SettingsSource.ofFile(file))));
    assertEquals(SettingsSource.ofFile(tempDir.resolve("run/not_there.yaml")).getDescription(), problem.getSource());
  }

  /**
   * Intermodal writer settings whose writers share every top level value, written out, write one file: the writers'
   * own keys inline in its intermodal section, and no file of a writer; read back it gives the same settings
   * ("Written out")
   */
  @Test
  public void intermodalWriterWrittenOutAsOneFile() throws IOException {
    var settings = new PlanitIntermodalWriterSettings();
    settings.getNetworkSettings().setFileName("roads.xml");
    settings.getZoningSettings().setRemoveDanglingZones(false);
    var file = tempDir.resolve("run/intermodal.yaml");

    settings.writeToYamlFile(file, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);

    var lines = Files.readAllLines(file);
    assertTrue(lines.containsAll(List.of("intermodal:", "  network:", "    fileName: roads.xml", "  zoning:",
        "    removeDanglingZones: false")));
    assertFalse(Files.exists(file.resolveSibling("intermodal_network.yaml")));
    var readBack =
        PlanitIntermodalWriterSettings.createFromYaml(List.of(SettingsSource.ofFile(file)));
    assertEquals("roads.xml", readBack.getNetworkSettings().getFileName());
    assertFalse(readBack.getZoningSettings().isRemoveDanglingZones());
  }

  /**
   * Intermodal writer settings whose network writer writes in a folder of its own, written out, write a file whose
   * intermodal section names a file for each of their nested settings, each written next to it, named after it
   * followed by the key, and read back give the same settings ("Written out with a file per writer")
   */
  @Test
  public void intermodalWriterWrittenOutWithItsNestedSettings() throws IOException {
    var settings = new PlanitIntermodalWriterSettings();
    settings.getNetworkSettings().setFileName("roads.xml");
    settings.getNetworkSettings().setOutputDirectory(tempDir.resolve("roads"));
    settings.getZoningSettings().setRemoveDanglingZones(false);
    var file = tempDir.resolve("run/intermodal.yaml");

    settings.writeToYamlFile(file, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);

    var lines = Files.readAllLines(file);
    assertTrue(lines.contains("intermodal:"));
    for (var key : List.of("network", "zoning", "serviceNetwork", "routedServices")) {
      var nestedSettingsFileName = "intermodal_" + key + ".yaml";
      assertTrue(lines.contains("  " + key + ": " + nestedSettingsFileName), key);
      assertTrue(Files.exists(file.resolveSibling(nestedSettingsFileName)), key);
    }
    var readBack =
        PlanitIntermodalWriterSettings.createFromYaml(List.of(SettingsSource.ofFile(file)));
    assertEquals("roads.xml", readBack.getNetworkSettings().getFileName());
    assertEquals(tempDir.resolve("roads"), Path.of(readBack.getNetworkSettings().getOutputDirectory()));
    assertFalse(readBack.getZoningSettings().isRemoveDanglingZones());
  }

  /** The service network and routed services writers, made from settings made from their files, keep those settings */
  @Test
  public void serviceWritersMadeFromTheirFiles() {
    var serviceNetworkSettings = PlanitServiceNetworkWriterSettings.createFromYaml(
        List.of(SettingsSource.ofText(WRITER_HEADER + "serviceNetwork:\n  fileName: lines.xml\n")));
    var routedServicesSettings = PlanitRoutedServicesWriterSettings.createFromYaml(
        List.of(SettingsSource.ofText(
            WRITER_HEADER + "routedServices:\n  fileName: services.xml\n  tripFrequencyTimeUnit: MINUTE\n")));

    assertSame(serviceNetworkSettings, PlanitServiceNetworkWriterFactory.create(serviceNetworkSettings).getSettings());
    assertSame(routedServicesSettings, PlanitRoutedServicesWriterFactory.create(routedServicesSettings).getSettings());
  }

  /**
   * The zoning and demands writers, made from settings made from their files, before anything is read, keep those
   * settings; the converter gives them the network and the zoning when converting
   */
  @Test
  public void zoningAndDemandsWritersMadeFromTheirFiles() {
    var zoningSettings = PlanitZoningWriterSettings.createFromYaml(
        List.of(SettingsSource.ofText(
            WRITER_HEADER + "zoning:\n  fileName: zones.xml\n  removeDanglingZones: false\n")));
    var demandsSettings = PlanitDemandsWriterSettings.createFromYaml(
        List.of(SettingsSource.ofText(WRITER_HEADER + "demands:\n  fileName: trips.xml\n")));

    assertSame(zoningSettings, PlanitZoningWriterFactory.create(zoningSettings).getSettings());
    assertSame(demandsSettings, PlanitDemandsWriterFactory.create(demandsSettings).getSettings());
  }

  /** The input directory set in code is the input source, as if a file in the working folder had given it */
  @Test
  public void inputDirectorySetsTheInputSource() throws URISyntaxException {
    var settings = new PlanitNetworkReaderSettings();
    settings.setInputDirectory("planit_osm");

    var fromText = PlanitNetworkReaderSettings.createFromYaml(
        List.of(SettingsSource.ofText(READER_HEADER + "inputSource: planit_osm\n")));
    assertEquals(Path.of("planit_osm").toAbsolutePath(), Path.of(settings.getInputSource().toURI()));
    assertEquals(Path.of(fromText.getInputSource().toURI()), Path.of(settings.getInputSource().toURI()));
  }

  /** A reader reads the same network from a folder holding its file as from that one file */
  @Test
  public void inputSourceAsAFolderOrAsOneFile() {
    var fromFolder = new PlanitNetworkReaderSettings();
    fromFolder.setInputSource(CONVERTER_TEST_INPUT.toString());
    var fromFile = new PlanitNetworkReaderSettings();
    fromFile.setInputSource(CONVERTER_TEST_INPUT.resolve("network.xml").toString());

    var linksFromFolder =
        PlanitNetworkReaderFactory.create(fromFolder).read().getTransportLayers().getFirst().getLinks().size();
    var linksFromFile =
        PlanitNetworkReaderFactory.create(fromFile).read().getTransportLayers().getFirst().getLinks().size();
    assertTrue(linksFromFolder > 0);
    assertEquals(linksFromFolder, linksFromFile);
  }
}
