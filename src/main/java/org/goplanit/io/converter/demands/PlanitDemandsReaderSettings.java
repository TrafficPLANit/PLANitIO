package org.goplanit.io.converter.demands;

import org.goplanit.converter.ConverterReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettingsSchema;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.zoning.Zoning;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.util.List;
import java.util.logging.Logger;

/**
 * Settings for the PLANit demands reader
 * 
 * @author markr
 *
 */
@SettingsSection(key = "demands", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the demands")
public class PlanitDemandsReaderSettings extends PlanitXmlReaderSettings implements ConverterReaderSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitDemandsReaderSettings.class.getCanonicalName());

  /**
   * Demands reader settings made from settings files, such as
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
  public static PlanitDemandsReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitDemandsReaderSettings.class);
  }

  /**
   * Constructor
   */
  public PlanitDemandsReaderSettings(){
    super();
  }

  /**
   * Constructor with input dir
   *
   * @param inputDirectory to use
   */
  public PlanitDemandsReaderSettings(final String inputDirectory){
    super(inputDirectory);
  }

  /**
   * Constructor with input dir and file ext
   *
   * @param inputDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitDemandsReaderSettings(final String inputDirectory, final String xmlFileExtension) {
    super(inputDirectory, xmlFileExtension);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Demands Reader Settings"));
    super.logSettings(level);
  }

}
