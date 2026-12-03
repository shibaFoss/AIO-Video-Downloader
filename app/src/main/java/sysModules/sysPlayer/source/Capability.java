package sysModules.sysPlayer.source;

/**
 * The knobs a source offers at resolve time.
 *
 * <p>Capabilities describe choices made while resolving, such as which quality to fetch.
 * They deliberately say nothing about what the player can do with a stream once it has
 * one: choosing an audio track, attaching subtitles or turning the video off are the
 * same everywhere and are not declared per source.
 */
public enum Capability {

  /** The source can be fetched at a chosen resolution. */
  RESOLUTION_CHOICE,

  /** The source offers several interchangeable links and the user picks one. */
  LINK_CHOICE,

  /** The source can be played as audio only, without fetching a video stream. */
  BANDWIDTH_AUDIO_ONLY
}
