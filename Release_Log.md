# Release Log

PLANitIO  Releases

## 0.5.0

**Enhancements**

#61 OD matrices follow their <zoneorder>: required on row and raw matrices, needed on cell-by-cell matrices without refs; raw matrices can be read again; written row matrices state their zone order; v1 row matrices convert with a zone order taken from their rows; written rows no longer end with a separator
#39 (Partial) Support for parsing and persisting custom input properties on link and node and other entities
#38 Prototype output type supported for bush/tree-based output
[GENERAL] added path geometry to path output as option + test
[GENERAL] Support milliseconds as time unit in output
[GENERAL] Improved formatting of output files
[GENERAL] Migrating to newer version of geotools

**Bug fixes**

#37 fixed an issue in referencing the xsd schemas in XML output 
[GENERAL] Files refer to their schema on goplanit.org by schema version, such as https://www.goplanit.org/xsd/v2/, whichever version of PLANit wrote them; the release location they would have used was broken and is removed
[GENERAL] The routed services reader reads the external id of the routed services as a whole, which the writer already wrote
[GENERAL] The routed services writer kept a frequency based trip's leg segments sorted by id instead of in the order travelled; it keeps their order now
[GENERAL] Reading routed services fails when a trip's leg segments are not in the order travelled, each starting at the service node where the previous one ends; writing logs it
#56 Without user classes, the default user class adopts the network's single mode whatever its id, and logs which mode it adopts; it referred to mode id 1
#57 A user class without a mode adopts the network's single mode, and logs which; it always failed to read
#58 A user class without a traveller type adopts the single traveller type defined, and logs which; it got none, and writing the demands back failed
#59 A cell-by-cell OD matrix without refs read as all zeros; it now follows the matrix's zone order (#61). A ref naming no OD zone, or a mix of elements with and without refs, now fails reading instead of dropping the demand
#60 An OD row matrix without refs crashed reading, and columns followed the order of the rows; rows and columns now follow the matrix's zone order (#61), and a zone without a row has no demand from it
#63 A tripref in a person's discrete demands schedule was skipped with a misleading message, or crashed reading when naming no trip; it is removed from the v2 schema (PLANitXMLGenerator #45) and now stops reading with an error naming it. Trips that belong to no tour are planned (#62); until then the writer reports and skips them
#64 Reading discrete demands left behind what it skipped: a household with an unknown zone, a tour with invalid times and a trip with an unknown mode stayed in the result, and so did tours nobody takes part in, such as those of skipped persons. These are now checked before registering, and tours nobody takes part in are removed with their sub-tours and trips through the modifier, with a warning
#65 A node's custom properties were neither read nor written, only a link's; they are now read into the node's input properties and written back, such as the OSM tags of nodes kept with retainOsmTags
#66 A node's name was written but not read; it is now read
#67 A transfer connectoid without an access zone, or whose access zone entries were all skipped, was kept connecting to nothing; the zoning reader now removes it through the modifier with a warning

## 0.4.0

**Enhancements**

* [General] Full support for converters (readers + writers) added
* [General] Full support for service network and routed services added
* #32 Update to JUnit5
* #28 Add support for InterModalReader that can also parse services directly (via newly added readWithServices())
* #27 Support CI though github actions and maven build
* #26 Implement a PlanitDemandsWriter compatible with the converter setup
* #25 Zoning and network writers do not log the number of elements they are persisting. Add some logging
* #22 Add support for writing service networks (and document how to do it in manual)

**Bug fixes**

* #29 Make sure that when reference ids from other planit components are persisted by a writer the mapping of the ids is sourced from parent id mappings
* #24 Network layer persist does not verify whether XML id is present, nor does it persist the supported modes

## 0.3.0

* refactored tests so we have a runner class that wraps the assignment and a helper class for the csv comparisons #14
* update default mode to car and use factory method in PLANit + update xsd so this can be persisted as well #8
* add support for parsing/writing transferzonegroups #16
* network writer does not persist crs properly. Should store epsg code, but stores name instead. this has been fixed #19
* coordinate reference system on zoning XML element is never parsed nor is content converted to network CRS. this has been fixed #12
* added tests for validating the correctness of reader/writer of intermodal component of zoning #15
* implemented intermodal writer to support direct persistence of both network and (transfer)zoning analogous to intermodal reader #18
* updated artifact id to conform with how this generally is setup, i.e. <application>-<subrepo> #21
* parsing of initial costs is unnecessarily slow. this has been improved #5
* add service network that can be defined on top of a physical network to represent service legs and service nodes (planit/#62)
* update packages to conform to new domain org.goplanit.* #23

## 0.2.0

* add LICENSE.TXT to each repository so it is clearly licensed (planit/#33)
* add support for parsing/persisting predefined modes
* add support for parsing default allowed link segment type modes based on their track type (road/rail) (planitio/#9)
* separated reading of network from inputbuilder into networkreader class such that we can separately parse networks consistent with the converter classes (planitio/#10)  
* allow an option to include XML validation in the Java if the user wishes (planitio/#4)
* allow External Ids (and xml ids) to be of String type (planitio/#1)
* centroid element must become optional, since it is not strictly needed (planitio/#2)
* support multi-layer networks in parser   

## 0.1.0

* moved to new repository (www.github.com/trafficplanit/PLANitIO
* split JAXB code generation off in its own repository (#7) - new repository is PLANitXMLGenerator

## 0.0.4

* PLANitIO now reads the value of <maxspeed> from <linksegment> and <linksegmenttype> and uses the smaller if they are both present and different (#12)
* Creation of bulky JAR file now done in PLANitALL project (#25)
* Refactor org.planit.planitio to org.planit.io (#4)
* Fixed bugs in Logging (#5)
* Generated JAR file contains all dependencies in full including PLANit and PLANitUtils (#6)
* PLANitIO now reads <maxspeed> from <linksegment> element (#12)
* When link segment has no link segment type specified, added a check if this is allowed (#14)
* Fixed inconsistency in auto-generated file names for csv and xml (use of underscores and spaces) (#19)
* Changed content of <csvdata> path in xml meta-data output to relative path to XML (#22)
* Demand configuration defaults are now verified and  populated correctly (#16)
* XSD reference added for OD and path output types  (#18)
* Added a description property to the outputconfiguration in Java and recorded in the metadata XML output file (#20)
* Location information on centroid no longer mandatory, default behaviour implemented (#17)
* Default link segment type now created (#11)
* Default mode now created (#10)
* Check that both link segments in a single link are in opposite directions (#13)

## 0.0.3

* Restructure resources directory to create easier to understand hierarchy (#1)

## 0.0.2

* Renamed PLANitXML to PLANitIO
* Refactored package names 
* Added OD OutputType to capture and record Skim matrices
* Added writing of Skim matrices to output formatters
* Common approach to adding and removing output properties from output formatters
* Some code refactored, particularly in BaseOutputFormatter and FileOutputFormatter to reuse common code for managing output between different output formatters
* Updated standard results files in unit tests to match updated output property names

## 0.0.1

First Release