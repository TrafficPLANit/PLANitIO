package org.goplanit.io.converter;

import org.goplanit.io.converter.demands.PlanitDemandsWriterSettings;
import org.goplanit.io.converter.demands.PlanitDiscreteDemandsWriterSettings;
import org.goplanit.io.converter.intermodal.PlanitIntermodalWriterSettings;
import org.goplanit.io.converter.network.PlanitNetworkWriterSettings;
import org.goplanit.io.converter.pricing.PlanitNetworkPricingWriterSettings;
import org.goplanit.io.converter.service.PlanitRoutedServicesWriterSettings;
import org.goplanit.io.converter.service.PlanitServiceNetworkWriterSettings;
import org.goplanit.io.converter.zoning.PlanitZoningWriterSettings;
import org.goplanit.utils.settings.SettingsSchema;

/**
 * The layout of the PLANit writer settings sources: the keys every writer shares at the top level, then the section of
 * the writer's own type, or the section {@code intermodal} giving the settings of each writer the intermodal
 * writer holds
 * <p>
 * For example, a zoning writer's source and an intermodal writer's source naming it, the network writer's keys
 * inline:
 * </p>
 * <pre>
 * planitIoWriterSettings: 1
 * outputDirectory: out
 * country: Australia
 * zoning:
 *   fileName: zones.xml
 *   removeDanglingZones: false
 *
 * planitIoWriterSettings: 1
 * outputDirectory: out
 * intermodal:
 *   network:
 *     fileName: roads.xml
 *   zoning: zoning_writer.yaml
 * </pre>
 * <p>
 * The keys every writer shares, on {@link PlanitXmlWriterSettings}, sit at the top level, so one source of those keys
 * alone serves every writer; a writer's own keys, its file name among them, sit in its section. The schema lists the
 * sections, one class each, which extend the class giving the header or, for the intermodal writer, lie outside it, so
 * it lives apart from that class.
 * </p>
 *
 * @author markr
 */
public final class PlanitXmlWriterSettingsSchema {

  /** Not instantiable, everything is static */
  private PlanitXmlWriterSettingsSchema() {
  }

  /** the schema of every PLANit writer settings source */
  public static final SettingsSchema SCHEMA = new SettingsSchema(PlanitNetworkWriterSettings.class,
      PlanitZoningWriterSettings.class, PlanitDemandsWriterSettings.class, PlanitDiscreteDemandsWriterSettings.class,
      PlanitServiceNetworkWriterSettings.class, PlanitRoutedServicesWriterSettings.class,
      PlanitNetworkPricingWriterSettings.class, PlanitIntermodalWriterSettings.class);
}
