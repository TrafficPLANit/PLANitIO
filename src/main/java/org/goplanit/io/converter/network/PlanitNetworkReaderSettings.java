package org.goplanit.io.converter.network;

import org.goplanit.converter.ConverterReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettingsSchema;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.util.List;
import java.util.logging.Logger;

/**
 * Configurable settings for the PLANit network reader
 * 
 * @author markr
 *
 */
@SettingsSection(key = "network", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the network")
public class PlanitNetworkReaderSettings extends PlanitXmlReaderSettings implements ConverterReaderSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitNetworkReaderSettings.class.getCanonicalName());

  /**
   * Network reader settings made from settings files, such as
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
  public static PlanitNetworkReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitNetworkReaderSettings.class);
  }

  /**
   * Default constructor. Expected that the user provides the input path at some point later
   */
  public PlanitNetworkReaderSettings() {
    super();
  }

  /**
   * Constructor.
   *
   * @param inputPathDirectory to use
   */
  public PlanitNetworkReaderSettings(final String inputPathDirectory) {
    super(inputPathDirectory);
  }

  /**
   * Constructor.
   * 
   * @param inputPathDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitNetworkReaderSettings(final String inputPathDirectory, final String xmlFileExtension) {
    super(inputPathDirectory, xmlFileExtension);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Network Reader Settings"));
    super.logSettings(level);
  }

}
