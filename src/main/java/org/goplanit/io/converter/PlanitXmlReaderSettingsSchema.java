package org.goplanit.io.converter;

import org.goplanit.io.converter.demands.PlanitDemandsReaderSettings;
import org.goplanit.io.converter.demands.PlanitDiscreteDemandsReaderSettings;
import org.goplanit.io.converter.intermodal.PlanitIntermodalReaderSettings;
import org.goplanit.io.converter.network.PlanitNetworkReaderSettings;
import org.goplanit.io.converter.pricing.PlanitNetworkPricingReaderSettings;
import org.goplanit.io.converter.service.PlanitRoutedServicesReaderSettings;
import org.goplanit.io.converter.service.PlanitServiceNetworkReaderSettings;
import org.goplanit.io.converter.zoning.PlanitZoningReaderSettings;
import org.goplanit.utils.settings.SettingsSchema;

/**
 * The layout of the PLANit reader settings sources: the keys every reader shares at the top level, then the section of
 * the reader's own type, or the section {@code intermodal} giving the settings of each reader the intermodal
 * reader holds
 * <p>
 * For example, a network reader's source and an intermodal reader's source naming it, the input source given
 * there for every reader, the named file giving the network reader its own:
 * </p>
 * <pre>
 * planitIoReaderSettings: 1
 * inputSource: planit_osm
 * syncXmlIdsToIds: true
 *
 * planitIoReaderSettings: 1
 * inputSource: planit
 * intermodal:
 *   network: network_reader.yaml
 * </pre>
 * <p>
 * Every key of a PLANit reader is shared, on {@link PlanitXmlReaderSettings}, so a reader's source holds no section of
 * its own type and serves any reader. The schema lists the sections, one class each, besides the header and the shared
 * keys on that class, so it lives apart from it, as the sections are classes extending it and the intermodal reader's
 * settings, outside it.
 * </p>
 *
 * @author markr
 */
public final class PlanitXmlReaderSettingsSchema {

  /** Not instantiable, everything is static */
  private PlanitXmlReaderSettingsSchema() {
  }

  /** the schema of every PLANit reader settings source */
  public static final SettingsSchema SCHEMA = new SettingsSchema(PlanitNetworkReaderSettings.class,
      PlanitZoningReaderSettings.class, PlanitDemandsReaderSettings.class, PlanitDiscreteDemandsReaderSettings.class,
      PlanitServiceNetworkReaderSettings.class, PlanitRoutedServicesReaderSettings.class,
      PlanitNetworkPricingReaderSettings.class, PlanitIntermodalReaderSettings.class);
}
