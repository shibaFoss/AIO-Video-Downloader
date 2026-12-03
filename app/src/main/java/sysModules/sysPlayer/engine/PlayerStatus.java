package sysModules.sysPlayer.engine;

public enum PlayerStatus {

  IDLE,
  BUFFERING,
  READY,
  COMPLETED,
  ERROR;

  public boolean isActive() {
    return this == BUFFERING || this == READY;
  }
}
