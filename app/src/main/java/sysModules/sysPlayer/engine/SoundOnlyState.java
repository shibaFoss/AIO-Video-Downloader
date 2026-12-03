package sysModules.sysPlayer.engine;

/**
 * Whether the media the player holds has a picture of its own.
 *
 * <p>The answer is about the media and not about the player. A media that is
 * re-buffering after a seek is the same media it was a moment ago and it still
 * has the same tracks, so the answer is taken when the tracks are known and it
 * is held until the player is emptied.
 *
 * <p>Without this the answer flickers. A seek takes the player out of its ready
 * state for a moment, and a fact that is only true while the player is ready
 * says "there is a picture of its own" and then "there is not" in the space of
 * a breath. The screen believed it: the picture behind the visualiser went
 * away and came back, and it was fetched again while it did.
 */
final class SoundOnlyState {
	
	/**
	 * The answer, as far as it is known.
	 */
	private boolean soundOnly;
	
	/**
	 * Whether the answer has been established at all.
	 */
	private boolean known;
	
	/**
	 * The player is ready and its tracks are known.
	 *
	 * @param hasVideoTracks whether the media has a picture of its own
	 */
	void onReady(boolean hasVideoTracks) {
		soundOnly = !hasVideoTracks;
		known = true;
	}
	
	/**
	 * The player was emptied. There is nothing to say about a media that is not
	 * there any more, and the next one has to say for itself.
	 */
	void onEmptied() {
		soundOnly = false;
		known = false;
	}
	
	/**
	 * Whether the media the player holds has no picture of its own.
	 *
	 * @return true when it is known that it has none
	 */
	boolean isSoundOnly() {
		return known && soundOnly;
	}
}
