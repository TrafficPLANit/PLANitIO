package org.goplanit.io.converter.service;

import java.util.List;

import org.goplanit.utils.network.layer.service.ServiceLegSegment;
import org.goplanit.utils.service.routed.RoutedTrip;
import org.goplanit.utils.service.routed.RoutedTripFrequency;
import org.goplanit.utils.service.routed.RoutedTripSchedule;

import java.util.stream.Collectors;

/**
 * Checks that the service leg segments of a routed trip are listed in the order travelled, each starting at the
 * service node where the previous one ends. Used by the PLANit routed services reader (fails) and writer (logs).
 */
class RoutedTripLegOrder {

  private RoutedTripLegOrder() {
  }

  /** the leg segments of a trip, in the order listed */
  private static List<ServiceLegSegment> legSegmentsOf(RoutedTrip trip) {
    if (trip instanceof RoutedTripSchedule) {
      return ((RoutedTripSchedule) trip).streamRelativeLegTimings()
          .map(timing -> timing.getParentLegSegment()).collect(Collectors.toList());
    }
    if (trip instanceof RoutedTripFrequency) {
      return ((RoutedTripFrequency) trip).streamLegSegments().collect(Collectors.toList());
    }
    return List.of();
  }

  /**
   * Find the first two leg segments of the trip that do not join up
   *
   * @param trip to check
   * @return description of the first two leg segments that do not join up, null when all do
   */
  static String findDiscontinuity(RoutedTrip trip) {
    var legSegments = legSegmentsOf(trip);
    for (int index = 1; index < legSegments.size(); ++index) {
      String gap = describeGap(trip, legSegments.get(index - 1), legSegments.get(index));
      if (gap != null) {
        return gap;
      }
    }
    return null;
  }

  /**
   * Check that one leg segment of a trip follows on from the previous one
   *
   * @param trip the leg segments belong to
   * @param previous leg segment, may be null when there is none
   * @param current leg segment
   * @return description of the gap, null when current starts where previous ends, or either is null
   */
  static String describeGap(RoutedTrip trip, ServiceLegSegment previous, ServiceLegSegment current) {
    if (previous == null || current == null
        || previous.getDownstreamServiceNode().equals(current.getUpstreamServiceNode())) {
      return null;
    }
    return String.format("Service leg segments of routed trip %s are not in the order travelled: leg segment %s " +
            "ends at service node %s, but the next one, %s, starts at service node %s", trip.getXmlId(),
        previous.getXmlId(), previous.getDownstreamServiceNode().getXmlId(), current.getXmlId(),
        current.getUpstreamServiceNode().getXmlId());
  }
}
