package org.goplanit.io.converter.intermodal;

import org.goplanit.converter.ConverterReaderSettings;
import org.goplanit.io.converter.network.PlanitNetworkReaderSettings;
import org.goplanit.io.converter.service.PlanitRoutedServicesReaderSettings;
import org.goplanit.io.converter.service.PlanitServiceNetworkReader;
import org.goplanit.io.converter.service.PlanitServiceNetworkReaderSettings;
import org.goplanit.io.converter.zoning.PlanitZoningReaderSettings;
import org.goplanit.io.converter.PlanitXmlReaderSettingsSchema;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.settings.SettingsSchema;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.YamlWriteSettingsSupport;
import org.goplanit.utils.settings.annotations.DelegatedToSyncedInternalSettingsKeys;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsSection;

import java.util.List;
import java.util.logging.Logger;

/**
 * Settings of PLANit intermodal reader
 * <p>
 * Its settings file gives, at its top level, the keys every reader it holds shares, applied to each of them, and in
 * its section {@code intermodal} each reader's own settings: a settings file relative to it, the keys of the reader's
 * section, or a list of both stacked in order, a later entry winning, such as
 * </p>
 * <pre>
 * planitIoReaderSettings: 1
 * inputSource: planit
 * intermodal:
 *   zoning: zoning.yaml
 * </pre>
 * <p>
 * where {@code zoning.yaml} can give the zoning reader an input source of its own. A named file is read as it would be
 * on its own, so a zoning reader made on its own reads the same file; a reader no key gives keeps its defaults but for
 * the shared keys.
 * </p>
 *
 * @author markr
 *
 */
@SettingsHeader(key = "planitIoReaderSettings", version = 1)
@SettingsSection(key = "intermodal", level = SettingsKeyLevel.STANDARD,
    description = "The settings of the readers held, each a settings file relative to this file, "
        + "its keys, or a list of both")
public class PlanitIntermodalReaderSettings implements ConverterReaderSettings, YamlWriteSettingsSupport {

  private static final Logger LOGGER = Logger.getLogger(PlanitIntermodalReaderSettings.class.getCanonicalName());

  /** the network settings to use */
  protected final PlanitNetworkReaderSettings networkSettings;
  
  /** the zoning settings to use */
  protected final PlanitZoningReaderSettings zoningSettings;

  /** the service settings to use, only relevant when reading with services */
  protected final PlanitServiceNetworkReaderSettings serviceNetworkSettings;

  /** the service settings to use, only relevant when reading with services */
  protected final PlanitRoutedServicesReaderSettings routedServicesSettings;

  /**
   * Intermodal reader settings made from settings files, such as
   * <pre>
   * planitIoReaderSettings: 1
   * inputSource: sydney
   * intermodal:
   *   network: network_reader.yaml
   * </pre>
   * <p>
   * The sources apply in order, a later one winning for a replacing key.
   * </p>
   *
   * @param sources in the order they apply
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found in the sources
   */
  public static PlanitIntermodalReaderSettings createFromYaml(List<SettingsSource> sources) {
    return new SettingsYamlLoader(PlanitXmlReaderSettingsSchema.SCHEMA, sources)
        .create(PlanitIntermodalReaderSettings.class);
  }

  /**
   * Default constructor
   */
  public PlanitIntermodalReaderSettings() {
    this(new PlanitNetworkReaderSettings(),new PlanitZoningReaderSettings());
  }

  /**
   * Constructor
   *
   * @param inputPathDirectory to use
   */
  public PlanitIntermodalReaderSettings(final String inputPathDirectory) {
    this(new PlanitNetworkReaderSettings(inputPathDirectory), new PlanitZoningReaderSettings(inputPathDirectory));
  }

  /**
   * Constructor
   * 
   * @param inputPathDirectory to use
   * @param xmlFileExtension to use
   */
  public PlanitIntermodalReaderSettings(final String inputPathDirectory, final String xmlFileExtension) {
    this(
        new PlanitNetworkReaderSettings(inputPathDirectory, xmlFileExtension),
        new PlanitZoningReaderSettings(inputPathDirectory, xmlFileExtension));
  }      
  
  /**
   * Constructor
   * 
   * @param networkSettings to use
   * @param zoningSettings to use
   */
  public PlanitIntermodalReaderSettings(
      final PlanitNetworkReaderSettings networkSettings,
      final PlanitZoningReaderSettings zoningSettings) {
    this(
        networkSettings,
        zoningSettings,
        new PlanitServiceNetworkReaderSettings(),
        new PlanitRoutedServicesReaderSettings());
    for (var nestedSettings : List.of(serviceNetworkSettings, routedServicesSettings)) {
      nestedSettings.setInputSource(networkSettings.getInputSource());
      nestedSettings.setXmlFileExtension(networkSettings.getXmlFileExtension());
    }
  }

  /**
   * Constructor
   *
   * @param networkSettings to use
   * @param zoningSettings to use
   * @param serviceNetworkSettings to use
   * @param routedServicesSettings to use
   */
  public PlanitIntermodalReaderSettings(
      final PlanitNetworkReaderSettings networkSettings,
      final PlanitZoningReaderSettings zoningSettings,
      final PlanitServiceNetworkReaderSettings serviceNetworkSettings,
      final PlanitRoutedServicesReaderSettings routedServicesSettings) {
    this.networkSettings = networkSettings;
    this.zoningSettings = zoningSettings;
    this.serviceNetworkSettings = serviceNetworkSettings;
    this.routedServicesSettings = routedServicesSettings;
  }


  /**
   * {@inheritDoc}
   */
  @Override
  public void reset() {
    getNetworkSettings().reset();
    getZoningSettings().reset();
    getServiceNetworkSettings().reset();
    getRoutedServicesSettings().reset();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void logSettings(int level) {
    LOGGER.info(LoggingUtils.settingsHeader("PLANit Intermodal Reader Settings"));
    getNetworkSettings().logSettings(level);
    getZoningSettings().logSettings(level);
    getServiceNetworkSettings().logSettings(level);
    getRoutedServicesSettings().logSettings(level);
  }

  /** provide access to the network reader settings
   * @return network reader settings
   */
  @NestedSettingsKey(key = "network", level = SettingsKeyLevel.STANDARD,
      description = "The settings of the network reader: a settings file relative to this file, "
          + "its keys, or a list of both")
  public PlanitNetworkReaderSettings getNetworkSettings() {
    return networkSettings;
  }

  /** provide access to the zoning reader settings
   * @return zoning reader settings
   */
  @NestedSettingsKey(key = "zoning", level = SettingsKeyLevel.STANDARD,
      description = "The settings of the zoning reader: a settings file relative to this file, "
          + "its keys, or a list of both")
  public PlanitZoningReaderSettings getZoningSettings() {
    return zoningSettings;
  }

  /** provide access to the routed services settings
   * @return routed services settings
   */
  @NestedSettingsKey(key = "routedServices", level = SettingsKeyLevel.UNCOMMON,
      description = "The settings of the routed services reader: a settings file relative to this file, "
          + "its keys, or a list of both")
  public PlanitRoutedServicesReaderSettings getRoutedServicesSettings() {
    return routedServicesSettings;
  }

  /** provide access to the servicesNetworkSettings
   * @return servicesNetworkSettings
   */
  @NestedSettingsKey(key = "serviceNetwork", level = SettingsKeyLevel.UNCOMMON,
      description = "The settings of the service network reader: a settings file relative to this file, "
          + "its keys, or a list of both")
  public PlanitServiceNetworkReaderSettings getServiceNetworkSettings() {
    return serviceNetworkSettings;
  }

  /** set the input path directory used for all underlying component settings
   * @param inputDirectory to use
   */
  @DelegatedToSyncedInternalSettingsKeys("inputSource")
  public void setInputDirectory(String inputDirectory) {
    getNetworkSettings().setInputDirectory(inputDirectory);
    getZoningSettings().setInputDirectory(inputDirectory);
    getServiceNetworkSettings().setInputDirectory(inputDirectory);
    getRoutedServicesSettings().setInputDirectory(inputDirectory);

  }

  /**
   * {@inheritDoc}
   */
  @Override
  public SettingsSchema getSettingsSchema() {
    return PlanitXmlReaderSettingsSchema.SCHEMA;
  }

}
