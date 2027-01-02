package org.goplanit.io.test.integration.converter;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.goplanit.converter.intermodal.IntermodalConverterFactory;
import org.goplanit.converter.network.NetworkConverterFactory;
import org.goplanit.converter.zoning.ZoningConverterFactory;
import org.goplanit.io.converter.intermodal.PlanitIntermodalReader;
import org.goplanit.io.converter.intermodal.PlanitIntermodalReaderFactory;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriter;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriterFactory;
import org.goplanit.io.converter.network.PlanitNetworkReader;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.network.PlanitNetworkWriter;
import org.goplanit.io.converter.network.PlanitNetworkWriterFactory;
import org.goplanit.io.converter.zoning.PlanitZoningReader;
import org.goplanit.io.converter.zoning.PlanitZoningReaderFactory;
import org.goplanit.io.converter.zoning.PlanitZoningWriter;
import org.goplanit.io.converter.zoning.PlanitZoningWriterFactory;
import org.goplanit.io.converter.zoning.PlanitZoningWriterSettings;
import org.goplanit.io.test.integration.TestBase;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.ServiceNetwork;
import org.goplanit.service.routed.RoutedServices;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.locale.CountryNames;
import org.goplanit.utils.test.LogRecorder;
import org.goplanit.utils.zoning.connectoid.Connectoid;
import org.goplanit.xml.utils.JAXBUtils;
import org.goplanit.zoning.Zoning;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.xmlunit.builder.Input;
import org.xmlunit.matchers.CompareMatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * JUnit test cases for the converters provided in the PLANit native format
 * 
 * @author markr
 *
 */
public class ConverterTest extends TestBase {

  /** the logger */
  private static Logger LOGGER = null;


  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(ConverterTest.class);
    } 
  }

  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
    IdGenerator.reset();
  }
  
  /**
   * Test that reading a PLANit network in native format and then writing it results in the same
   * files as the original input that was read.
   */
  @Test
  public void testPlanit2PlanitNetworkConverter() {
    try {
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"converter_test").toString();
      final String inputPath = Path.of(projectPath, "input").toString();
      
      /* reader */
      PlanitNetworkReader planitReader = PlanitNetworkReaderFactory.create();
      planitReader.getSettings().setInputDirectory(inputPath);
      
      /* writer */
      PlanitNetworkWriter planitWriter = PlanitNetworkWriterFactory.create(projectPath, CountryNames.AUSTRALIA);
      
      /* convert */
      NetworkConverterFactory.create(planitReader, planitWriter).convert();
      
      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath, "network.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"network.xml").toString())));
      
    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that reading a PLANit zoning in native format and writing it with a writer made from its settings alone, the
   * converter giving it the network the reader read, results in the same file as the original input that was read
   *
   * @param outputPath to write to
   */
  @Test
  public void testPlanit2PlanitZoningConverter(@TempDir Path outputPath) {
    try {
      final String inputPath = Path.of(TEST_CASE_PATH.toString(), "converter_test", "input").toString();

      /* reader, on the network its network reader reads */
      PlanitNetworkReader networkReader = PlanitNetworkReaderFactory.create();
      networkReader.getSettings().setInputDirectory(inputPath);
      PlanitZoningReader planitReader = PlanitZoningReaderFactory.create(networkReader);
      planitReader.getSettings().setInputDirectory(inputPath);

      /* writer, made without a network */
      PlanitZoningWriter planitWriter = PlanitZoningWriterFactory.create(
          new PlanitZoningWriterSettings(outputPath.toString(), CountryNames.AUSTRALIA));

      /* convert */
      ZoningConverterFactory.create(planitReader, planitWriter).convert();

      org.hamcrest.MatcherAssert.assertThat(
          Input.fromFile(outputPath.resolve("zoning.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath, "zoning.xml").toString())));

    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that a PLANit zoning writer made without a network refuses to write a zoning on its own, outside a converter
   *
   * @param outputPath to write to
   */
  @Test
  public void testPlanitZoningWriterWithoutNetworkRefusesToWrite(@TempDir Path outputPath) {
    final String inputPath = Path.of(TEST_CASE_PATH.toString(), "converter_test", "input").toString();

    PlanitNetworkReader networkReader = PlanitNetworkReaderFactory.create();
    networkReader.getSettings().setInputDirectory(inputPath);
    PlanitZoningReader zoningReader = PlanitZoningReaderFactory.create(networkReader);
    zoningReader.getSettings().setInputDirectory(inputPath);
    Zoning zoning = zoningReader.read();

    PlanitZoningWriter planitWriter = PlanitZoningWriterFactory.create(
        new PlanitZoningWriterSettings(outputPath.toString(), CountryNames.AUSTRALIA));
    assertThrows(PlanItRunTimeException.class, () -> planitWriter.write(zoning));
  }

  /**
   * Read the input zoning of the converter test on its network, from the raw XML given
   *
   * @param xmlZoning to read
   * @param network it refers to
   * @return the zoning read and the number of warnings of the zoning reader
   */
  private static org.goplanit.utils.misc.Pair<Zoning, Integer> readZoning(
      org.goplanit.xml.generated.v2.XMLElementMacroscopicZoning xmlZoning, MacroscopicNetwork network) {
    var zoning = new Zoning(network.getIdGroupingToken(), network);
    int warnings = LogRecorder.countWarnings(PlanitZoningReader.class,
        () -> PlanitZoningReaderFactory.create(xmlZoning, network, zoning).read());
    return org.goplanit.utils.misc.Pair.of(zoning, warnings);
  }

  /**
   * A transfer connectoid gives access to at least one transfer zone: reading the zoning with one connectoid without
   * an access zone, and one whose only entry is skipped (a PT vehicle stop entry without link segments), removes both
   * with a warning each, and the connectoid ids stay contiguous (#67)
   */
  @Test
  public void testTransferConnectoidWithoutAccessZoneIsRemoved() {
    final Path inputPath = Path.of(TEST_CASE_PATH.toString(), "converter_test", "input");
    PlanitNetworkReader networkReader = PlanitNetworkReaderFactory.create();
    networkReader.getSettings().setInputDirectory(inputPath.toString());
    var network = (MacroscopicNetwork) networkReader.read();
    var zoningFile = new File[] {inputPath.resolve("zoning.xml").toFile()};

    var asGiven = readZoning(JAXBUtils.generateInstanceFromXml(zoningFile,
        org.goplanit.xml.generated.v2.XMLElementMacroscopicZoning.class,
        org.goplanit.xml.generated.v1.XMLElementMacroscopicZoning.class, null), network);

    var xmlZoning = JAXBUtils.generateInstanceFromXml(zoningFile,
        org.goplanit.xml.generated.v2.XMLElementMacroscopicZoning.class,
        org.goplanit.xml.generated.v1.XMLElementMacroscopicZoning.class, null);
    var xmlConnectoids = xmlZoning.getIntermodal().getTransferzoneaccess().getConnectoids();
    var withoutAccessZone = xmlConnectoids.get(0);
    withoutAccessZone.getAccesszones().clear();
    var withSkippedEntry = xmlConnectoids.get(1);
    withSkippedEntry.getAccesszones().get(0).setLsrefs(null);
    var broken = readZoning(xmlZoning, network);
    var zoning = broken.first();

    assertEquals(asGiven.first().getTransferConnectoids().size() - 2, zoning.getTransferConnectoids().size());
    /* a warning for each removed, and the message for the skipped entry */
    assertEquals(asGiven.second() + 3, broken.second());
    for (var removed : List.of(withoutAccessZone, withSkippedEntry)) {
      assertEquals(0, zoning.getTransferConnectoids().stream()
          .filter(connectoid -> removed.getId().equals(connectoid.getXmlId())).count());
    }
    var ids = Stream.concat(zoning.getOdConnectoids().stream(), zoning.getTransferConnectoids().stream())
        .map(Connectoid::getId).sorted().collect(Collectors.toList());
    assertEquals(LongStream.range(0, ids.size()).boxed().collect(Collectors.toList()), ids);
  }

  /**
   * Test that reading a planit intermodal network (network and (pt) zoning) in native format and then writing it results in the same
   * files as the original input that was read.
   */
  @Test
  public void testPlanit2PlanitIntermodalNoServicesConverter() {
    try {
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"converter_test").toString();
      final String inputPath = Path.of(projectPath, "input").toString();
      
      /* reader */
      PlanitIntermodalReader planitReader = PlanitIntermodalReaderFactory.create();
      planitReader.getSettings().setInputDirectory(inputPath);
      
      /* writer */
      PlanitIntermodalWriter planitWriter = PlanitIntermodalWriterFactory.create(projectPath, CountryNames.AUSTRALIA);
      
      /* convert */
      IntermodalConverterFactory.create(planitReader, planitWriter).convert();
      
      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath, "network.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"network.xml").toString())));
      
      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath,"zoning.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"zoning.xml").toString())));
      
    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that reading a planit intermodal network (network and (pt) zoning) in native format and then writing it results in the same
   * files as the original input that was read.
   */
  @Test
  public void testPlanit2PlanitIntermodalServicesConverter() {
    try {
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"converter_test").toString();
      final String inputPath = Path.of(projectPath, "input").toString();

      /* reader */
      PlanitIntermodalReader planitReader = PlanitIntermodalReaderFactory.create(inputPath);

      /* writer */
      PlanitIntermodalWriter planitWriter = PlanitIntermodalWriterFactory.create(projectPath, CountryNames.AUSTRALIA);

      /* convert */
      IntermodalConverterFactory.create(planitReader, planitWriter).convertWithServices();

      /* network and zoning already tested in #test_planit_2_planit_intermodal_no_services_converter

      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath,"service_network.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"service_network.xml").toString())));

      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath,"routed_services.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"routed_services.xml").toString())));

    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that a factory-created intermodal reader and writer are reusable. Factory-created readers own the PLANit
   * entities they populate, so reusing the reader is expected to create fresh entities for each conversion pass.
   */
  @Test
  public void testPlanit2PlanitIntermodalConverterReuse() {
    try {
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"converter_test").toString();
      final String inputPath = Path.of(projectPath, "input").toString();

      /* reader */
      PlanitIntermodalReader planitReader = PlanitIntermodalReaderFactory.create(inputPath);

      /* writer */
      PlanitIntermodalWriter planitWriter = PlanitIntermodalWriterFactory.create(projectPath, CountryNames.AUSTRALIA);

      /* convert twice with the same converter-backed reader/writer pair */
      var converter = IntermodalConverterFactory.create(planitReader, planitWriter);
      converter.convert();
      converter.convertWithServices();

      org.hamcrest.MatcherAssert.assertThat(
          Input.fromFile(Path.of(projectPath, "network.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"network.xml").toString())));

      org.hamcrest.MatcherAssert.assertThat(
          Input.fromFile(Path.of(projectPath,"zoning.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"zoning.xml").toString())));

      org.hamcrest.MatcherAssert.assertThat(
          Input.fromFile(Path.of(projectPath,"service_network.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"service_network.xml").toString())));

      org.hamcrest.MatcherAssert.assertThat(
          Input.fromFile(Path.of(projectPath,"routed_services.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(inputPath,"routed_services.xml").toString())));

    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that a reader with caller-provided toPopulate entities is intentionally single-use. The reader cannot safely
   * infer whether appending the same input again is valid for caller-owned objects, so reuse must fail explicitly.
   */
  @Test
  public void testPlanit2PlanitIntermodalCallerProvidedToPopulateReuseThrows() {
    final String projectPath = Path.of(TEST_CASE_PATH.toString(),"converter_test").toString();
    final String inputPath = Path.of(projectPath, "input").toString();

    IdGroupingToken idToken = IdGroupingToken.collectGlobalToken();
    MacroscopicNetwork network = new MacroscopicNetwork(idToken);
    Zoning zoning = new Zoning(idToken, network.getNetworkGroupingTokenId());
    ServiceNetwork serviceNetwork = new ServiceNetwork(idToken, network);
    RoutedServices routedServices = new RoutedServices(idToken, serviceNetwork);

    PlanitIntermodalReader planitReader = PlanitIntermodalReaderFactory.create(
        inputPath,
        ".xml",
        network,
        zoning,
        serviceNetwork,
        routedServices);
    PlanitIntermodalWriter planitWriter = PlanitIntermodalWriterFactory.create(projectPath, CountryNames.AUSTRALIA);
    var converter = IntermodalConverterFactory.create(planitReader, planitWriter);

    try {
      converter.convert();
    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }

    assertThrows(PlanItRunTimeException.class, converter::convertWithServices);
  }

}
