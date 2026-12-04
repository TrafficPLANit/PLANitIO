package org.goplanit.io.converter.pricing;

import java.util.List;
import java.util.logging.Logger;

import org.goplanit.converter.ConverterReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettingsSchema;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

/**
 * Configurable settings for the PLANit network pricing reader
 * <p>
 * The pricing reader takes only the keys every PLANit reader shares: where to read from, the file extension, and
 * whether to sync XML ids to ids. It has settings of its own so a settings file names the reader it is for, and so
 * its settings are logged under its own header.
 * </p>
 *
 * @author markr
 */
@SettingsSection(key = "networkPricing", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the network pricing")
public class PlanitNetworkPricingReaderSettings extends PlanitXmlReaderSettings implements ConverterReaderSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitNetworkPricingReaderSettings.class.getCanonicalName());

  /**
   * Network pricing reader settings made from settings files, such as
   * <pre>
   * planitIoReaderSettings: 1
   * inputSource: sydney
   * </pre>
   * <p>
   * The sources apply in order, a later one winning for a replacing key.
   * </p>
   *
   * @param sources in the order they apply
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found in the sources
   */
  public static PlanitNetworkPricingReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitNetworkPricingReaderSettings.class);
  }

  /**
   * Constructor
   */
  public PlanitNetworkPricingReaderSettings() {
    super();
  }

  /**
   * Constructor
   *
   * @param inputPathDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitNetworkPricingReaderSettings(final String inputPathDirectory, final String xmlFileExtension) {
    super(inputPathDirectory, xmlFileExtension);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Network Pricing Reader Settings"));
    super.logSettings(level);
  }
}
