package org.goplanit.io.converter.intermodal;

import org.goplanit.converter.FileBasedConverterWriterSettings;
import org.goplanit.converter.intermodal.IntermodalWriterSettings;
import org.goplanit.io.converter.network.PlanitNetworkWriterSettings;
import org.goplanit.io.converter.service.PlanitRoutedServicesWriterSettings;
import org.goplanit.io.converter.service.PlanitServiceNetworkWriterSettings;
import org.goplanit.io.converter.zoning.PlanitZoningWriterSettings;
import org.goplanit.io.converter.PlanitXmlWriterSettingsSchema;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSchema;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Settings for PLANit intermodal writer
 * <p>
 * Its settings file gives, at its top level, the keys every writer it holds shares, such as the output directory,
 * applied to each of them, and in its section {@code intermodal} each writer's own settings: a settings file relative
 * to it, the keys of the writer's section, or a list of both stacked in order, a later entry winning, such as
 * </p>
 * <pre>
 * planitIoWriterSettings: 1
 * outputDirectory: out
 * country: Australia
 * intermodal:
 *   network:
 *     fileName: roads.xml
 *   zoning: [zoning_writer.yaml, {fileName: zones.xml}]
 * </pre>
 * <p>
 * A writer no key gives keeps its defaults but for the shared keys. Written out, it writes this one file when every
 * writer shares the values at the top level, otherwise its file and one file per writer next to it, named after the
 * key.
 * </p>
 *
 * @author markr
 *
 */
@SettingsHeader(key = "planitIoWriterSettings", version = 1)
@SettingsSection(key = "intermodal", level = SettingsKeyLevel.STANDARD,
    description = "The settings of the writers held, each a settings file relative to this file, "
        + "its keys, or a list of both")
public class PlanitIntermodalWriterSettings extends IntermodalWriterSettings {

  private static final Logger LOGGER = Logger.getLogger(PlanitIntermodalWriterSettings.class.getCanonicalName());

  /** the network settings to use */
  protected final PlanitNetworkWriterSettings networkSettings;
  
  /** the zoning settings to use */
  protected final PlanitZoningWriterSettings zoningSettings;

  /** the service network settings to use */
  protected final PlanitServiceNetworkWriterSettings serviceNetworkSettings;

  /** the routed services settings to use */
  protected final PlanitRoutedServicesWriterSettings routedServicesSettings;

  /**
   * {@inheritDoc}
   */
  @Override
  protected Stream<? extends FileBasedConverterWriterSettings> streamNestedSettings() {
    return Stream.of(getNetworkSettings(), getZoningSettings(), getServiceNetworkSettings(),
        getRoutedServicesSettings());
  }

  /**
   * Intermodal writer settings made from settings files, such as
   * <pre>
   * planitIoWriterSettings: 1
   * outputDirectory: out
   * intermodal:
   *   network:
   *     fileName: roads.xml
   * </pre>
   * <p>
   * The sources apply in order, a later one winning for a replacing key.
   * </p>
   *
   * @param sources in the order they apply
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found in the sources
   */
  public static PlanitIntermodalWriterSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlWriterSettingsSchema.SCHEMA, sources)
        .create(PlanitIntermodalWriterSettings.class);
  }

  /**
   * Default constructor
   */
  public PlanitIntermodalWriterSettings() {
    this( new PlanitNetworkWriterSettings(),
          new PlanitZoningWriterSettings(),
          new PlanitServiceNetworkWriterSettings(),
          new PlanitRoutedServicesWriterSettings());
  }
  
  /**
   * Constructor
   * 
   * @param outputDirectory to use
   * @param countryName to use
   */
  public PlanitIntermodalWriterSettings(final String outputDirectory, final String countryName) {
    this(
            new PlanitNetworkWriterSettings(outputDirectory, countryName),
            new PlanitZoningWriterSettings(outputDirectory, countryName),
            new PlanitServiceNetworkWriterSettings(outputDirectory, countryName),
            new PlanitRoutedServicesWriterSettings(outputDirectory, countryName));
  }      
  
  /**
   * Constructor
   * 
   * @param networkSettings to use
   * @param zoningSettings to use
   * @param serviceNetworkSettings to use
   * @param routedServicesSettings to use
   */
  public PlanitIntermodalWriterSettings(
          final PlanitNetworkWriterSettings networkSettings,
          final PlanitZoningWriterSettings zoningSettings,
          final PlanitServiceNetworkWriterSettings serviceNetworkSettings,
          final PlanitRoutedServicesWriterSettings routedServicesSettings) {
    this.networkSettings = networkSettings;
    this.zoningSettings = zoningSettings;
    this.serviceNetworkSettings = serviceNetworkSettings;
    this.routedServicesSettings = routedServicesSettings;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Intermodal Writer Settings"));
    super.logSettings(level);
  }

  /** Collect zoning settings
   * 
   * @return zoning settings
   */
  @NestedSettingsKey(key = "zoning", level = SettingsKeyLevel.STANDARD,
      description = "The settings of the zoning writer: a settings file relative to this file, "
          + "its keys, or a list of both")
  public PlanitZoningWriterSettings getZoningSettings() {
    return zoningSettings;
  }

  /** Collect network settings
   *
   * @return network settings
   */
  @NestedSettingsKey(key = "network", level = SettingsKeyLevel.STANDARD,
      description = "The settings of the network writer: a settings file relative to this file, "
          + "its keys, or a list of both")
  public  PlanitNetworkWriterSettings getNetworkSettings() {
    return networkSettings;
  }

  /** Collect service network settings
   *
   * @return service network settings
   */
  @NestedSettingsKey(key = "serviceNetwork", level = SettingsKeyLevel.UNCOMMON,
      description = "The settings of the service network writer: a settings file relative to this file, "
          + "its keys, or a list of both")
  public  PlanitServiceNetworkWriterSettings getServiceNetworkSettings() {
    return serviceNetworkSettings;
  }

  /** Collect routed services settings
   *
   * @return routed services settings
   */
  @NestedSettingsKey(key = "routedServices", level = SettingsKeyLevel.UNCOMMON,
      description = "The settings of the routed services writer: a settings file relative to this file, "
          + "its keys, or a list of both")
  public  PlanitRoutedServicesWriterSettings getRoutedServicesSettings() {
    return routedServicesSettings;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public SettingsSchema getSettingsSchema() {
    return PlanitXmlWriterSettingsSchema.SCHEMA;
  }

}
