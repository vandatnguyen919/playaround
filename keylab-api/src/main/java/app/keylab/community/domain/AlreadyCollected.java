package app.keylab.community.domain;

/** The build or switch is in the collection already (409). */
public class AlreadyCollected extends CommunityException {

    public AlreadyCollected() {
        super("Already in this collection");
    }
}
