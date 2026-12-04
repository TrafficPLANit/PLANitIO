# PLANitIO
![Master Branch](https://github.com/TrafficPLANit/PLANitIO/actions/workflows/maven_master.yml/badge.svg?branch=master)
![Develop Branch](https://github.com/TrafficPLANit/PLANitIO/actions/workflows/maven_develop.yml/badge.svg?branch=develop)

PLANit IO project which uses XML input and generates XML and CSV output. this reflects the default input and output
format of PLANit.

For more information on PLANit such as the user the manual, licensing, installation, getting started, reference
documentation, and more, please visit [www.goPLANit.org](http://www.goplanit.org)

## Coordinate order

Every coordinate in a PLANit XML file (`gml:pos`, `gml:posList`, `gml:coordinates`) is easting or longitude first,
then northing or latitude, whatever axis order the EPSG registry defines for the file's `srsname` code. So in
`EPSG:4326` (WGS84), `<gml:pos>150.512796 -34.900145</gml:pos>` is longitude 150.51, latitude -34.90, near Sydney. A
file without `srsname` is in WGS84, longitude first. PLANitIO reads and writes every file this way; why is explained in
the [PLANitUtils readme](https://github.com/TrafficPLANit/PLANitUtils/blob/develop/README.md#coordinate-order).

## Settings files

The PLANit readers' and writers' settings can be made from YAML settings files.
How the files, their keys and the annotations behind them work is explained in the
[PLANitUtils technical readme](https://github.com/TrafficPLANit/PLANitUtils/blob/develop/technical_readme.md).

A minimal file:

```yaml
planitIoReaderSettings: 1
inputSource: sydney
```

made into settings and used with

```java
// inputSource: the folder of the PLANit files to read
var settings = PlanitNetworkReaderSettings.createFromYaml(
    List.of(SettingsSource.ofFile(Path.of("planit_reader.yaml"))));
var reader = PlanitNetworkReaderFactory.create(settings);
```

A relative path in a file is read against the folder of that file. The list can hold several files, applied in
order, so a later file changes what an earlier one set.

Every key with its description and default, a starting point for a file of your own, is written by

```java
new PlanitNetworkWriterSettings().writeToYamlFile(Path.of("planit_network_writer.yaml"),
    SettingsFileContentType.ALL_KEYS, true, true);
```

with any of these settings classes:

| Reads or writes | Reader settings (`planitIoReaderSettings`) | Writer settings (`planitIoWriterSettings`) |
|---|---|---|
| network | `PlanitNetworkReaderSettings` | `PlanitNetworkWriterSettings` |
| zoning | `PlanitZoningReaderSettings` | `PlanitZoningWriterSettings` |
| service network | `PlanitServiceNetworkReaderSettings` | `PlanitServiceNetworkWriterSettings` |
| routed services | `PlanitRoutedServicesReaderSettings` | `PlanitRoutedServicesWriterSettings` |
| demands | `PlanitDemandsReaderSettings` | `PlanitDemandsWriterSettings` |
| discrete demands | `PlanitDiscreteDemandsReaderSettings` | `PlanitDiscreteDemandsWriterSettings` |
| network pricing | `PlanitNetworkPricingReaderSettings` | `PlanitNetworkPricingWriterSettings` |
| all of the above | `PlanitIntermodalReaderSettings` | `PlanitIntermodalWriterSettings` |

Keys without a default, such as `inputSource`, are written commented out, to fill in.

## Development

### Maven build

PLANit IO has the following PLANit specific dependencies (See pom.xml):

* planit-parentpom
* planit-core
* planit-utils
* planit-xml

### Maven deploy

Distribution management is setup via the parent pom such that Maven deploys this project to the PLANit online
repository (also specified in the parent pom). To enable deployment ensure that you setup your credentials correctly in
your settings.xml as otherwise the deployment will fail.

### PLANitXMLGenerator

This project relies on PLANitXMLGenerator to provide the Java classes that are compatible with the underlying XML
schemas and inputs that are parsed. Whenever the schema changes re-generate the classes via this separate project. If
you do not, a mismatch between the used classes and the underlying XML input occurs causing failure in parsing PLANit
inputs.
 
### Testing Documentation

The "docs" directory contains the documents:- 

- *Unit Tests and Integration Tests.md*, which describes the test suite which has been written to PLANitIO;
- *Generating JavaDoc for a Java Project in Eclipse.md*, which explains how to create the documentation for the Java
  code.

### Git Branching model

We adopt GitFlow as per https://nvie.com/posts/a-successful-git-branching-model/
