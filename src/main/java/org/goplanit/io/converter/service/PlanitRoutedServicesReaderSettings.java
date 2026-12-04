package org.goplanit.io.converter.service;

import org.goplanit.converter.ConverterReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettingsSchema;
import org.goplanit.network.ServiceNetwork;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.util.List;
import java.util.logging.Logger;

/**
 * Configurable settings for the PLANit routed services reader
 * 
 * @author markr
 *
 */
@SettingsSection(key = "routedServices", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the routed services")
public class PlanitRoutedServicesReaderSettings extends PlanitXmlReaderSettings implements ConverterReaderSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitRoutedServicesReaderSettings.class.getCanonicalName());

  /**
   * Routed services reader settings made from settings files, such as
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
  public static PlanitRoutedServicesReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitRoutedServicesReaderSettings.class);
  }

  /**
   * Constructor
   *
   */
  public PlanitRoutedServicesReaderSettings() {
    this(null, DEFAULT_XML_EXTENSION);
  }

  /**
   * Constructor.
   *
   * @param inputPathDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitRoutedServicesReaderSettings(final String inputPathDirectory, final String xmlFileExtension) {
    super(inputPathDirectory, xmlFileExtension);
  }

  
  /**
   * Constructor.
   * 
   * @param parentNetwork to use 
   * @param inputPathDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitRoutedServicesReaderSettings(
      final ServiceNetwork parentNetwork, final String inputPathDirectory, final String xmlFileExtension) {
    super(inputPathDirectory, xmlFileExtension);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Routed Services Reader Settings"));
    super.logSettings(level);
  }

}
