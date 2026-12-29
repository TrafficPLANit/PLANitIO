package org.goplanit.io.xml.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests of {@link PlanitSchema}: a file refers to its schema on goplanit.org by schema version, whichever version of
 * PLANit wrote it
 *
 * @author markr
 */
public class PlanitSchemaTest {

  /**
   * The URI is goplanit.org's xsd directory, the schema version and the schema file
   */
  @Test
  public void testSchemaUri() {
    assertEquals("https://www.goplanit.org/xsd/v2/macroscopicnetworkinput.xsd",
        PlanitSchema.createPlanitSchemaUri(PlanitSchema.MACROSCOPIC_NETWORK_XSD, "v2"));
    assertEquals("https://www.goplanit.org/xsd/v3/metadata.xsd",
        PlanitSchema.createPlanitSchemaUri(PlanitSchema.METADATA_XSD, "v3"));
  }

  /**
   * Without a schema version, the latest is used, the one PLANit writes
   */
  @Test
  public void testLatestSchemaVersionUri() {
    assertEquals("https://www.goplanit.org/xsd/" + PlanitSchema.LATEST_SCHEMA_VERSION + "/routedservicesinput.xsd",
        PlanitSchema.createPlanitSchemaUri(PlanitSchema.ROUTED_SERVICES_XSD));
    assertEquals(PlanitSchema.MACROSCOPIC_NETWORK_XSD_SCHEMA_URI_DEV,
        PlanitSchema.createPlanitSchemaUri(PlanitSchema.MACROSCOPIC_NETWORK_XSD));
  }
}
