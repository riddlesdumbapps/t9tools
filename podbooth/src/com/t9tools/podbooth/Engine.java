package com.t9tools.podbooth;

/** What makes the sound. The real one is Exo; tests use a stand-in. All on the main thread. */
interface Engine {
    interface Listener { void ready(); void waiting(boolean on); void ended(); void failed(boolean network); void chapters(java.util.List<Player.Part> l); }
    void open(String uri, long pos, boolean play); void play(); void pause(); void seek(long pos); long position(); long length();
    void speed(float s); void gaps(int level); void voice(int level); void loud(float v); void levels(float[] to); void release();
}
