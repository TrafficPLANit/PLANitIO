package org.goplanit.io.converter.service;

import org.goplanit.converter.ConverterReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettingsSchema;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.util.List;
import java.util.logging.Logger;

/**
 * Configurable settings for the PLANit service network reader
 * 
 * @author markr
 *
 */
@SettingsSection(key = "serviceNetwork", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the service network")
public class PlanitServiceNetworkReaderSettings extends PlanitXmlReaderSettings implements ConverterReaderSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitServiceNetworkReaderSettings.class.getCanonicalName());

  /**
   * Service network reader settings made from settings files, such as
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
  public static PlanitServiceNetworkReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitServiceNetworkReaderSettings.class);
  }

  /**
   * Constructor.
   *
   * @param inputPathDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitServiceNetworkReaderSettings(final String inputPathDirectory, final String xmlFileExtension) {
    super(inputPathDirectory, xmlFileExtension);
  }

  /**
   * Constructor
   */
  public PlanitServiceNetworkReaderSettings() {
    super();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Service Network Reader Settings"));
    super.logSettings(level);
  }


}
