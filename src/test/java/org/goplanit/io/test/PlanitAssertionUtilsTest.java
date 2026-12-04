package org.goplanit.io.test;

import org.goplanit.io.converter.network.PlanitNetworkWriterSettings;
import org.goplanit.utils.misc.FileUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests of {@link PlanitAssertionUtils}: coordinates compare as similar within a tolerance, as the last decimal written
 * can differ between Linux and Windows, while coordinates further apart, or a different number of them, do not
 *
 * @author markr
 */
public class PlanitAssertionUtilsTest {

  /** reference link coordinates, as written on one system */
  private static final String REFERENCE_POS_LIST =
      "966689.22102306 -4296029.70671378 966687.14960887 -4296023.69909503";

  /** reference node coordinates */
  private static final String REFERENCE_POS = "966715.94975302 -4296198.45451516";

  /**
   * Write a network file holding one link's position list and one node's position, in the given folder
   *
   * @param folder to write in
   * @param posList the link's coordinates
   * @param pos the node's coordinates
   * @throws IOException when the file cannot be written
   */
  private static void writeNetworkFile(Path folder, String posList, String pos) throws IOException {
    FileUtils.writeStringCreatingParentDirectories(folder.resolve(PlanitNetworkWriterSettings.DEFAULT_NETWORK_XML),
        "<macroscopicnetwork xmlns:gml=\"http://www.opengis.net/gml\">"
            + "<link><gml:LineString><gml:posList>" + posList + "</gml:posList></gml:LineString></link>"
            + "<node><gml:Point><gml:pos>" + pos + "</gml:pos></gml:Point></node>"
            + "</macroscopicnetwork>");
  }

  /** folder of the result and reference files */
  @TempDir
  public Path tempDir;

  /** Coordinates differing in the last of eight decimals, as Linux and Windows can write them, are similar */
  @Test
  public void testCoordinatesWithinToleranceAreSimilar() throws IOException {
    writeNetworkFile(tempDir.resolve("reference"), REFERENCE_POS_LIST, REFERENCE_POS);
    writeNetworkFile(tempDir.resolve("result"),
        "966689.22102306 -4296029.70671378 966687.14960887 -4296023.69909504", "966715.94975302 -4296198.45451517");

    assertDoesNotThrow(
        () -> PlanitAssertionUtils.assertNetworkFilesSimilar(tempDir.resolve("result"), tempDir.resolve("reference")));
  }

  /** Coordinates a millimetre apart, or fewer coordinates, are not similar */
  @Test
  public void testCoordinatesBeyondToleranceDiffer() throws IOException {
    writeNetworkFile(tempDir.resolve("reference"), REFERENCE_POS_LIST, REFERENCE_POS);
    writeNetworkFile(tempDir.resolve("millimetre"),
        "966689.22102306 -4296029.70671378 966687.14960887 -4296023.70009503", REFERENCE_POS);
    writeNetworkFile(tempDir.resolve("fewer"), "966689.22102306 -4296029.70671378", REFERENCE_POS);

    assertThrows(AssertionError.class, () -> PlanitAssertionUtils.assertNetworkFilesSimilar(
        tempDir.resolve("millimetre"), tempDir.resolve("reference")));
    assertThrows(AssertionError.class, () -> PlanitAssertionUtils.assertNetworkFilesSimilar(
        tempDir.resolve("fewer"), tempDir.resolve("reference")));
  }
}
