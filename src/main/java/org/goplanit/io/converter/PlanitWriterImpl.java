package org.goplanit.io.converter;

import org.goplanit.converter.CrsWriterImpl;
import org.goplanit.io.xml.util.PlanitSchema;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.id.IdMapperType;
import org.goplanit.xml.utils.JAXBUtils;
import org.goplanit.utils.misc.FileUtils;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.Logger;

/**
 * Common functionality for writing in the native PLANit format across different writers
 * 
 * @author markr
 *
 * @param <T> type to generate with this writer
 */
public abstract class PlanitWriterImpl<T> extends CrsWriterImpl<T>{
  
  /** the logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitWriterImpl.class.getCanonicalName());

  /** convert to xml writer settings if possible
   * @return xml writer settings
   */
  protected PlanitXmlWriterSettings getSettingsAsXmlWriterSettings(){
    if(!(getSettings() instanceof PlanitXmlWriterSettings)) {
      throw new PlanItRunTimeException("Planit writer settings expected to be of type PlanitXmlWriterSettings, " +
          "this is not the case");
    }
    return ((PlanitXmlWriterSettings)getSettings());
  }

  /**
   * Persist the populated XML memory model to disk using JAXb
   * 
   * @param xmlRootElement to persist from
   * @param rootElementClazz the type of the root element object
   * @param planitSchemaName schema the XML complies with
   */
  protected void persist(final Object xmlRootElement, final Class<?> rootElementClazz, final String planitSchemaName) {
    PlanitXmlWriterSettings xmlWriterSettings = getSettingsAsXmlWriterSettings();

    PlanItRunTimeException.throwIf(
        xmlWriterSettings.getOutputDirectory()==null || xmlWriterSettings.getOutputDirectory().isBlank(),
        "no output directory provided, unable to persist in native Planit XML format");
    PlanItRunTimeException.throwIf(
        xmlWriterSettings.getFileName()==null || xmlWriterSettings.getFileName().isBlank(),
        "no output file name provided, unable to persist in native Planit XML format");
    Path outputDir = Paths.get(xmlWriterSettings.getOutputDirectory());
    Path outputPath = Paths.get(xmlWriterSettings.getOutputDirectory(), xmlWriterSettings.getFileName());
    
    /* create the directory, and any missing above it, if it does not exist */
    PlanItRunTimeException.throwIf(!FileUtils.createDirectoryFrom(outputDir.toAbsolutePath().normalize().toString()),
        "Unable to create output directory for %s", outputDir.toAbsolutePath());
    
    try {      
      JAXBUtils.marshalAndNormalize(
          xmlRootElement, rootElementClazz, outputPath, PlanitSchema.createPlanitSchemaUri(planitSchemaName));
    }catch(Exception e) {
      LOGGER.severe(e.getMessage());
      throw new PlanItRunTimeException("Unable to persist PLANit network in native format");
    }
  }

  /** Constructor
   * 
   * @param idMapperType to use
   */
  protected PlanitWriterImpl(IdMapperType idMapperType) {
    super(idMapperType);
  }

}
