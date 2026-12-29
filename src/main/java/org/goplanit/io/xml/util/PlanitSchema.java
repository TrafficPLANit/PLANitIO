package org.goplanit.io.xml.util;

import org.goplanit.xml.utils.XsdLatestVersion;

/**
 * Helper class to deal with XSD schema related locations for the various XML components
 * 
 * @author markr
 *
 */
public class PlanitSchema {

  /**
   * The URI of an xsd schema of the given schema version on goplanit.org
   *
   * @param xsdFileName of the schema
   * @param schemaVersion of the schema, such as v2
   * @return the URI
   */
  private static String createSchemaUri(String xsdFileName, String schemaVersion) {
    return XSD_SCHEMA_URI_GENERIC + schemaVersion + "/" + xsdFileName;
  }

  /** latest known version from PLANitXml */
  public static final String LATEST_SCHEMA_VERSION = XsdLatestVersion.VERSION;

  /** schema for network */
  public static final String MACROSCOPIC_NETWORK_XSD= "macroscopicnetworkinput.xsd";

  /** schema for macroscopic demand */
  public static final String MACROSCOPIC_DEMAND_XSD= "macroscopicdemandinput.xsd";

  /** schema for discrete demand */
  public static final String DISCRETE_DEMAND_XSD = "discretedemandinput.xsd";

  /** schema for network pricing */
  public static final String NETWORK_PRICING_XSD = "networkpricinginput.xsd";

  /** schema for zoning */
  public static final String MACROSCOPIC_ZONING_XSD= "macroscopiczoninginput.xsd";

  /** schema for service network */
  public static final String SERVICE_NETWORK_XSD= "servicenetworkinput.xsd";

  /** schema for routed services */
  public static final String ROUTED_SERVICES_XSD= "routedservicesinput.xsd";

  /** metadata schema XSD name*/
  public static final String METADATA_XSD= "metadata.xsd";

  /** schema for combined input XSD */
  public static final String MACROSCOPIC_COMBINED_INPUT_XSD= "macroscopicinput.xsd";
  
  /** the schema URI location (dir) of XML components, followed by the schema version **/
  public static final String XSD_SCHEMA_URI_GENERIC = "https://www.goplanit.org/xsd/";
  
  /** the schema URI location of planit macroscopic network input of the latest schema version **/
  public static final String MACROSCOPIC_NETWORK_XSD_SCHEMA_URI_DEV =
      createSchemaUri(MACROSCOPIC_NETWORK_XSD, LATEST_SCHEMA_VERSION);

  /** the schema URI location of planit macroscopic zoning input of the latest schema version **/
  public static final String MACROSCOPIC_ZONING_XSD_SCHEMA_URI_DEV =
      createSchemaUri(MACROSCOPIC_ZONING_XSD, LATEST_SCHEMA_VERSION);

  /** the schema URI location of planit macroscopic demand input of the latest schema version **/
  public static final String MACROSCOPIC_DEMAND_XSD_SCHEMA_URI_DEV =
      createSchemaUri(MACROSCOPIC_DEMAND_XSD, LATEST_SCHEMA_VERSION);

  /** the schema URI location of planit discrete demand input of the latest schema version **/
  public static final String DISCRETE_DEMAND_XSD_SCHEMA_URI_DEV =
      createSchemaUri(DISCRETE_DEMAND_XSD, LATEST_SCHEMA_VERSION);

  /** the schema URI location of planit service network input of the latest schema version **/
  public static final String SERVICE_NETWORK_XSD_SCHEMA_URI_DEV =
      createSchemaUri(SERVICE_NETWORK_XSD, LATEST_SCHEMA_VERSION);

  /** the schema URI location of planit routed services input of the latest schema version **/
  public static final String ROUTED_SERVICES_XSD_SCHEMA_URI_DEV =
      createSchemaUri(ROUTED_SERVICES_XSD, LATEST_SCHEMA_VERSION);
  

  /**
   * Dummy constructor as never instantiated
   */
  private PlanitSchema() {
    // compliance to avoid javadoc warnings
  }
  
  /** create the URI reference for the xsd schema: the schemas are published on goplanit.org under
   * {@code XSD_SCHEMA_URI_GENERIC} followed by the schema version, such as
   * https://www.goplanit.org/xsd/v2/macroscopicnetworkinput.xsd. Only the schemas of releases are published there, and
   * a schema version only changes in a backward compatible way, so a file keeps referring to a schema it is valid for,
   * whichever version of PLANit wrote it
   *
   * @param xsdFileName to create URI reference for
   * @param schemaVersion  to use
   * @return PLANit compatible URI reference
   */
  public static String createPlanitSchemaUri(String xsdFileName, String schemaVersion) {
    return createSchemaUri(xsdFileName, schemaVersion);
  }

  /**
   * Identical to {@link #createPlanitSchemaUri(String, String)} but with latest known version injected
   * @param xsdFileName to use
   * @return uri
   */
  public static String createPlanitSchemaUri(String xsdFileName) {
    return createPlanitSchemaUri(xsdFileName, PlanitSchema.LATEST_SCHEMA_VERSION);
  }
}
