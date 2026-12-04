package org.goplanit.io.converter.pricing;

import java.util.List;
import java.util.logging.Logger;

import org.goplanit.converter.ConverterWriterSettings;
import org.goplanit.io.converter.PlanitXmlWriterSettings;
import org.goplanit.io.converter.PlanitXmlWriterSettingsSchema;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

/**
 * Configurable settings for the PLANit network pricing writer
 * <p>
 * The pricing writer takes only the keys every PLANit writer shares, with its own default file name. It has settings
 * of its own so a settings file names the writer it is for, and so its settings are logged under its own header. A
 * pricing holds no geometry, so no country is used.
 * </p>
 *
 * @author markr
 */
@SettingsSection(key = "networkPricing", level = SettingsKeyLevel.STANDARD,
    description = "The settings of writing the network pricing")
public class PlanitNetworkPricingWriterSettings extends PlanitXmlWriterSettings implements ConverterWriterSettings {

  /** the logger */
  private static final Logger LOGGER = Logger.getLogger(PlanitNetworkPricingWriterSettings.class.getCanonicalName());

  /** default network pricing file name to use */
  public static final String DEFAULT_NETWORK_PRICING_XML = "network_pricing.xml";

  /**
   * Network pricing writer settings made from settings files, such as
   * <pre>
   * planitIoWriterSettings: 1
   * outputDirectory: out
   * networkPricing:
   *   fileName: pricing.xml
   * </pre>
   * <p>
   * The sources apply in order, a later one winning for a replacing key.
   * </p>
   *
   * @param sources in the order they apply
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found in the sources
   */
  public static PlanitNetworkPricingWriterSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlWriterSettingsSchema.SCHEMA, sources)
        .create(PlanitNetworkPricingWriterSettings.class);
  }

  /**
   * Constructor
   */
  public PlanitNetworkPricingWriterSettings() {
    super();
    setFileName(DEFAULT_NETWORK_PRICING_XML);
  }

  /**
   * Constructor
   *
   * @param outputPathDirectory to use
   */
  public PlanitNetworkPricingWriterSettings(final String outputPathDirectory) {
    super(outputPathDirectory, DEFAULT_NETWORK_PRICING_XML, null /* no country used for a pricing */);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void reset() {
    super.reset();
    setFileName(DEFAULT_NETWORK_PRICING_XML);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Network Pricing Writer Settings"));
    super.logSettings(level);
  }
}
