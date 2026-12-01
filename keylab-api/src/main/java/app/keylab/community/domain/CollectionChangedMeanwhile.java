package app.keylab.community.domain;

/** The collection's version moved between If-Match and the write (412). */
public class CollectionChangedMeanwhile extends CommunityException {

    public CollectionChangedMeanwhile() {
        super("The collection changed meanwhile");
    }
}
