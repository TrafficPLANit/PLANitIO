package org.goplanit.io.test.integration.converter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import org.geotools.referencing.CRS;
import org.goplanit.io.test.util.PlanItIOTestHelper;
import org.goplanit.logging.Logging;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.layer.macroscopic.MacroscopicGridNetworkLayerGenerator;
import org.goplanit.utils.geo.PlanitCrsUtils;
import org.goplanit.utils.geo.PlanitJtsCrsUtils;
import org.goplanit.utils.geo.PlanitJtsUtils;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.mode.PredefinedModeType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the order of the two ordinates of PLANit XML coordinates: easting or longitude first, whatever axis order the
 * registry of the file's {@code srsname} code defines. Networks are written and read back in WGS84 (EPSG:4326) and in
 * the German grid (EPSG:31468), whose registry orders are latitude and northing first, and read from files in EPSG:4326
 * and without {@code srsname}
 * <p>
 * PLANit holds every coordinate easting or longitude first. A file read in the registry's order would swap them: near
 * Sydney longitude 151 would be read as a latitude, and any distance computed from it would fail. So the places used
 * here are chosen so a swap shows: longitudes beyond 90 degrees, and eastings and northings millions of metres apart.
 * </p>
 *
 * @author markr
 */
public class CoordinateOrderReaderWriterTest extends NetworkReaderWriterTestBase {

  /** the logger */
  private static Logger LOGGER = null;

  /** location of the coordinate order test cases */
  private static final Path COORDINATE_ORDER_PATH = Path.of(TEST_CASE_PATH.toString(), "coordinateorder");

  /** the length of the link of the test case files, 0.01 degree of longitude along latitude -33.9 */
  private static final double SYDNEY_LINK_LENGTH_KM = 0.925;

  /**
   * A network in PLANit's default geographic system, WGS84 longitude first, with a grid of two by two nodes 0.01 degree
   * apart, the first node at the given place
   *
   * @param longitude of the first node
   * @param latitude of the first node
   * @return the network
   */
  private static MacroscopicNetwork createGridNetwork(double longitude, double latitude) {
    var network = new MacroscopicNetwork(IdGroupingToken.collectGlobalToken());
    network.setCoordinateReferenceSystem(PlanitJtsCrsUtils.DEFAULT_GEOGRAPHIC_CRS);
    var car = network.getModes().getFactory().registerNew(PredefinedModeType.CAR);
    MacroscopicGridNetworkLayerGenerator.create(2, 2, network.getTransportLayers(), car).generate();
    int index = 0;
    for (var node : network.getTransportLayers().getFirst().getNodes()) {
      node.setPosition(PlanitJtsUtils.createPoint(longitude + 0.01 * (index / 2), latitude + 0.01 * (index % 2)));
      ++index;
    }
    return network;
  }

  /**
   * Write a network to the given directory in the system of the given code, then start ids afresh for reading it back
   *
   * @param network to write
   * @param destinationCode of the system to write in, such as {@code EPSG:4326}
   * @param directory to write the network file to
   */
  private static void writeNetwork(MacroscopicNetwork network, String destinationCode, Path directory) {
    writeNetwork(network, directory, writer -> writer.getSettings().setDestinationCoordinateReferenceSystem(
        PlanitCrsUtils.createCoordinateReferenceSystem(destinationCode)));
  }

  /**
   * The two ordinates of the position of the node with the given id, as written in a network file
   *
   * @param networkFile to look in
   * @param nodeXmlId of the node
   * @return its first and second ordinate
   * @throws IOException when the file cannot be read
   */
  private static double[] writtenNodePosition(Path networkFile, String nodeXmlId) throws IOException {
    var text = Files.readString(networkFile);
    var node = text.substring(text.indexOf("<node id=\"" + nodeXmlId + "\""));
    var start = node.indexOf("<gml:pos>") + "<gml:pos>".length();
    var ordinates = node.substring(start, node.indexOf("</gml:pos>", start)).trim().split("\\s+");
    return new double[] {Double.parseDouble(ordinates[0]), Double.parseDouble(ordinates[1])};
  }

  /**
   * Check a network read back holds each node at the two ordinates written for it
   *
   * @param networkFile as written
   * @param readBack the network read from it
   * @throws IOException when the file cannot be read
   */
  private static void assertNodesWhereWritten(Path networkFile, MacroscopicNetwork readBack) throws IOException {
    for (var node : readBack.getTransportLayers().getFirst().getNodes()) {
      var written = writtenNodePosition(networkFile, node.getXmlId());
      assertEquals(written[0], node.getPosition().getX(), 1e-6, node.getXmlId());
      assertEquals(written[1], node.getPosition().getY(), 1e-6, node.getXmlId());
    }
  }

  /**
   * Check a network was read in a system whose first axis is easting or longitude
   *
   * @param network read
   */
  private static void assertEastingFirst(MacroscopicNetwork network) {
    assertEquals(CRS.AxisOrder.EAST_NORTH, CRS.getAxisOrder(network.getCoordinateReferenceSystem()));
  }

  @BeforeAll
  public static void setUp() throws Exception {
    if (LOGGER == null) {
      LOGGER = Logging.createLogger(CoordinateOrderReaderWriterTest.class);
    }
  }

  @AfterAll
  public static void tearDown() {
    Logging.closeLogger(LOGGER);
    IdGenerator.reset();
  }

  // READING

  /**
   * A network in EPSG:4326 near Sydney is read longitude first, and the length of its link without a given length is
   * computed from its line string ("EPSG:4326 network near Sydney")
   */
  @Test
  public void wgs84NetworkNearSydneyReadLongitudeFirst() {
    var network = PlanItIOTestHelper.readNetwork(COORDINATE_ORDER_PATH.resolve("epsg4326"));

    assertEastingFirst(network);
    var link = network.getTransportLayers().getFirst().getLinks().getByXmlId("0");
    assertEquals(SYDNEY_LINK_LENGTH_KM, link.getLengthKm(), 0.005);
    assertEquals(0, readerWarnings.getCount());
  }

  /** The network pricing test's network, in EPSG:4326 near Sydney, is read longitude first */
  @Test
  public void pricingTestNetworkReadLongitudeFirst() {
    var network = PlanItIOTestHelper.readNetwork(Path.of(TEST_CASE_PATH.toString(), "networkpricing", "network"));

    assertEastingFirst(network);
    var node = network.getTransportLayers().getFirst().getNodes().getByXmlId("1");
    assertEquals(150.512796, node.getPosition().getX(), 1e-9);
  }

  /** A network without srsname is read in WGS84, longitude first ("Network without srsname") */
  @Test
  public void networkWithoutSrsnameReadLongitudeFirst() {
    var network = PlanItIOTestHelper.readNetwork(COORDINATE_ORDER_PATH.resolve("nosrsname"));

    assertEastingFirst(network);
    var link = network.getTransportLayers().getFirst().getLinks().getByXmlId("0");
    assertEquals(SYDNEY_LINK_LENGTH_KM, link.getLengthKm(), 0.005);
  }

  // WRITING

  /**
   * A network near Sydney written in EPSG:4326 gives each coordinate longitude first, and read back every node is where
   * it was written, in a system whose first axis is longitude ("Written in EPSG:4326 and read back")
   */
  @Test
  public void writtenInWgs84LongitudeFirstAndReadBack(@TempDir Path directory) throws IOException {
    var network = createGridNetwork(151.2, -33.9);
    writeNetwork(network, "EPSG:4326", directory);
    var networkFile = directory.resolve("network.xml");

    assertTrue(Files.readString(networkFile).contains("srsname=\"EPSG:4326\""));
    var firstNode = writtenNodePosition(networkFile, "0");
    assertEquals(151.2, firstNode[0], 1e-6, "first ordinate, the longitude");
    assertEquals(-33.9, firstNode[1], 1e-6, "second ordinate, the latitude");
    var readBack = PlanItIOTestHelper.readNetwork(directory);
    assertEastingFirst(readBack);
    assertNodesWhereWritten(networkFile, readBack);
  }

  /**
   * A network near Munich written in the German grid, EPSG:31468, gives each coordinate easting first, and read back
   * every node is where it was written ("Written in a northing-first registry system and read back")
   */
  @Test
  public void writtenInGermanGridEastingFirstAndReadBack(@TempDir Path directory) throws IOException {
    var network = createGridNetwork(11.58, 48.14);
    writeNetwork(network, "EPSG:31468", directory);
    var networkFile = directory.resolve("network.xml");

    var firstNode = writtenNodePosition(networkFile, "0");
    assertEquals(4_468_000, firstNode[0], 5_000, "first ordinate, the easting");
    assertEquals(5_334_000, firstNode[1], 5_000, "second ordinate, the northing");
    var readBack = PlanItIOTestHelper.readNetwork(directory);
    assertEastingFirst(readBack);
    assertNodesWhereWritten(networkFile, readBack);
  }
}
