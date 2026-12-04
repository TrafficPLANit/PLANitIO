package org.goplanit.io.converter.network;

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
 * configurable settings for the PLANit writer
 * 
 * @author markr
 *
 */
@SettingsSection(key = "network", level = SettingsKeyLevel.STANDARD,
    description = "The settings of writing the network")
public class PlanitNetworkWriterSettings extends PlanitXmlWriterSettings implements ConverterWriterSettings {
  
  /** the logger */
  @SuppressWarnings("unused")
  private static final Logger LOGGER = Logger.getLogger(PlanitNetworkWriterSettings.class.getCanonicalName());

  /** default network file name to use */
  public static final String DEFAULT_NETWORK_XML = "network.xml";
      
  /**
   * Network writer settings made from settings files, such as
   * <pre>
   * planitIoWriterSettings: 1
   * outputDirectory: out
   * network:
   *   fileName: roads.xml
   * </pre>
   * <p>
   * The sources apply in order, a later one winning for a replacing key.
   * </p>
   *
   * @param sources in the order they apply
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found in the sources
   */
  public static PlanitNetworkWriterSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlWriterSettingsSchema.SCHEMA, sources)
        .create(PlanitNetworkWriterSettings.class);
  }

  /**
   * Default constructor
   */
  public PlanitNetworkWriterSettings() {
    super();
    setFileName(DEFAULT_NETWORK_XML);
  }
  
  /**
   * Constructor with default file name
   * 
   * @param outputPathDirectory to use
   * @param countryName to use
   */
  public PlanitNetworkWriterSettings(final String outputPathDirectory, final String countryName) {
    super(outputPathDirectory, DEFAULT_NETWORK_XML, countryName);
  }  
    
  /**
   * Constructor
   * 
   * @param outputPathDirectory to use
   * @param fileName to use
   * @param countryName to use
   */
  public PlanitNetworkWriterSettings(String outputPathDirectory, final String fileName, String countryName) {
    super(outputPathDirectory, fileName, countryName);
  }  
  
  /**
   * {@inheritDoc}
   */
  @Override
  public void reset() {
    super.reset();
    setFileName(DEFAULT_NETWORK_XML);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Network Writer Settings"));
    super.logSettings(level);
  }
  
}
