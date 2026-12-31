package org.goplanit.io.test.integration.converter;

import org.goplanit.converter.demands.DemandsConverterFactory;
import org.goplanit.converter.intermodal.IntermodalConverterFactory;
import org.goplanit.converter.network.NetworkConverterFactory;
import org.goplanit.io.converter.demands.PlanitDemandsReaderFactory;
import org.goplanit.io.converter.demands.PlanitDemandsWriterFactory;
import org.goplanit.io.converter.intermodal.PlanitIntermodalReader;
import org.goplanit.io.converter.intermodal.PlanitIntermodalReaderFactory;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriter;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriterFactory;
import org.goplanit.io.converter.network.PlanitNetworkReader;
import org.goplanit.io.converter.network.PlanitNetworkReaderFactory;
import org.goplanit.io.converter.network.PlanitNetworkWriter;
import org.goplanit.io.converter.network.PlanitNetworkWriterFactory;
import org.goplanit.io.converter.zoning.PlanitZoningReaderFactory;
import org.goplanit.io.test.integration.TestBase;
import org.goplanit.logging.Logging;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.locale.CountryNames;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.xmlunit.builder.Input;
import org.xmlunit.matchers.CompareMatcher;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.fail;

/**
 * JUnit test cases for the converters provided in the PLANit native format that auto-convert from
 * (unqualified) v1 version to v2 version
 * 
 * @author markr
 *
 */
public class V1ToV2LegacyConverterTest extends TestBase {

  /** the logger */
  private static Logger LOGGER = null;


  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(V1ToV2LegacyConverterTest.class);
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
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"v1v2converter_test").toString();
      final String inputPath = Path.of(projectPath, "v1input").toString();
      final String referencePath = Path.of(projectPath, "v2refoutput").toString();
      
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
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(referencePath,"network.xml").toString())));
      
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
  public void testPlanit2PlanitIntermodalNoServicesConverter() {
    try {
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"v1v2converter_test").toString();
      final String inputPath = Path.of(projectPath, "v1input").toString();
      final String referencePath = Path.of(projectPath, "v2refoutput").toString();
      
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
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(referencePath,"network.xml").toString())));
      
      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath,"zoning.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(referencePath,"zoning.xml").toString())));
      
    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that reading a planit intermodal network (network and (pt) zoning) in native format and then
   * writing it results in the same
   * files as the original input that was read.
   */
  @Test
  public void testPlanit2PlanitIntermodalServicesConverter() {
    try {
      final String projectPath = Path.of(TEST_CASE_PATH.toString(),"v1v2converter_test").toString();
      final String inputPath = Path.of(projectPath, "v1input").toString();
      final String referencePath = Path.of(projectPath, "v2refoutput").toString();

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
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(referencePath,"service_network.xml").toString())));

      /* use non-deprecated hamcrest version instead of junit for comparing */
      org.hamcrest.MatcherAssert.assertThat(
          /* xml unit functionality comparing the two files */
          Input.fromFile(Path.of(projectPath,"routed_services.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(referencePath,"routed_services.xml").toString())));

    } catch (Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      fail();
    }
  }

  /**
   * Test that v1 demands with row matrices convert to v2 demands whose row matrices state their zone order, taken from
   * the v1 rows' refs
   */
  @Test
  public void testPlanit2PlanitDemandsConverter() throws Exception {
    final String projectPath = Path.of(TEST_CASE_PATH.toString(), "v1v2converter_test", "demands").toString();
    final String inputPath = Path.of(projectPath, "v1input").toString();
    final String referencePath = Path.of(projectPath, "v2refoutput").toString();

    var network = PlanitNetworkReaderFactory.create(inputPath).read();
    var zoning = PlanitZoningReaderFactory.create(inputPath, network).read();
    var outputDirectory = Files.createTempDirectory("planit_v1v2_demands");
    try {
      DemandsConverterFactory.create(
          PlanitDemandsReaderFactory.create(inputPath, network, zoning),
          PlanitDemandsWriterFactory.create(outputDirectory.toString(), zoning)).convert();

      org.hamcrest.MatcherAssert.assertThat(
          Input.fromFile(outputDirectory.resolve("demands.xml").toString()),
          CompareMatcher.isSimilarTo(Input.fromFile(Path.of(referencePath, "demands.xml").toString())));
    } finally {
      try (var files = Files.walk(outputDirectory)) {
        files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
      }
    }
  }

}
