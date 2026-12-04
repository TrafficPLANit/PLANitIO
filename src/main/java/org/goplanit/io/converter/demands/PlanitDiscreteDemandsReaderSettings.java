package org.goplanit.io.converter.demands;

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
 * Settings for the PLANit discrete demands reader
 * 
 * @author markr
 *
 */
@SettingsSection(key = "discreteDemands", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the discrete demands")
public class PlanitDiscreteDemandsReaderSettings extends PlanitXmlReaderSettings implements ConverterReaderSettings {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitDiscreteDemandsReaderSettings.class.getCanonicalName());

  /**
   * Discrete demands reader settings made from settings files, such as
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
  public static PlanitDiscreteDemandsReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitDiscreteDemandsReaderSettings.class);
  }

  /**
   * Constructor
   */
  public PlanitDiscreteDemandsReaderSettings(){
    super();
  }

  /**
   * Constructor with input dir
   *
   * @param inputDirectory to use
   */
  public PlanitDiscreteDemandsReaderSettings(final String inputDirectory){
    super(inputDirectory);
  }

  /**
   * Constructor with input dir and file ext
   *
   * @param inputDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitDiscreteDemandsReaderSettings(final String inputDirectory, final String xmlFileExtension) {
    super(inputDirectory, xmlFileExtension);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Discrete Demands Reader Settings"));
    super.logSettings(level);
  }

}
