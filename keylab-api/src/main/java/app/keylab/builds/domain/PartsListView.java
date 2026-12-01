package app.keylab.builds.domain;

/**
 * A build's parts list as BLD-07 answers it.
 *
 * @param version the build's row version, sent as the ETag
 */
public record PartsListView(PartsList list, long version, boolean isPublic) {
}
