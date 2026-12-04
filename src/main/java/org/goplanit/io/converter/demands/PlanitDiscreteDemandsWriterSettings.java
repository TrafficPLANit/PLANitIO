package org.goplanit.io.converter.demands;

import org.goplanit.converter.ConverterWriterSettings;
import org.goplanit.io.converter.PlanitXmlWriterSettings;
import org.goplanit.io.converter.PlanitXmlWriterSettingsSchema;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.text.DecimalFormat;
import java.util.List;
import java.util.logging.Logger;

/**
 * Configurable settings for the PLANit discrete demands writer.
 * 
 * @author markr
 *
 */
@SettingsSection(key = "discreteDemands", level = SettingsKeyLevel.STANDARD,
    description = "The settings of writing the discrete demands")
public class PlanitDiscreteDemandsWriterSettings extends PlanitXmlWriterSettings implements ConverterWriterSettings {

  /** the logger */
  @SuppressWarnings("unused")
  private static final Logger LOGGER = Logger.getLogger(PlanitDiscreteDemandsWriterSettings.class.getCanonicalName());

  /** Validate the settings
   *
   * @return true when valid, false otherwise
   */
  protected boolean validate() {
    return super.validate();
  }

  /** default demands file name to use */
  public static final String DEFAULT_DEMANDS_XML = "discrete_demands.xml";

  /**
   * Discrete demands writer settings made from settings files, such as
   * <pre>
   * planitIoWriterSettings: 1
   * outputDirectory: out
   * discreteDemands:
   *   fileName: discrete_demands.xml
   * </pre>
   * <p>
   * The sources apply in order, a later one winning for a replacing key.
   * </p>
   *
   * @param sources in the order they apply
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found in the sources
   */
  public static PlanitDiscreteDemandsWriterSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlWriterSettingsSchema.SCHEMA, sources)
        .create(PlanitDiscreteDemandsWriterSettings.class);
  }

  /**
   * Default constructor
   */
  public PlanitDiscreteDemandsWriterSettings() {
    super();
    setFileName(DEFAULT_DEMANDS_XML);
  }

  /**
   * Constructor, requires user to se file name
   *
   * @param outputPathDirectory to use
   */
  public PlanitDiscreteDemandsWriterSettings(final String outputPathDirectory) {
    this(outputPathDirectory, DEFAULT_DEMANDS_XML);
  }

  /**
   * Constructor
   *
   * @param outputPathDirectory to use
   * @param fileName to use
   */
  public PlanitDiscreteDemandsWriterSettings(String outputPathDirectory, final String fileName) {
    super(outputPathDirectory, fileName, null /* no country used for demands */);
  }  
  
  /**
   * {@inheritDoc}
   */
  @Override
  public void reset() {
    super.reset();
    setFileName(DEFAULT_DEMANDS_XML);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Discrete Demands Writer Settings"));
    super.logSettings(level);
  }

}
