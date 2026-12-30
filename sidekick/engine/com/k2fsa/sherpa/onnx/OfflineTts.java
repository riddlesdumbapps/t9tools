// Copyright 2024 Xiaomi Corporation. Shortened for Sidekick: no callbacks, and the app loads the library itself.
package com.k2fsa.sherpa.onnx;

public class OfflineTts {
    private long ptr;
    public OfflineTts(OfflineTtsConfig config) { ptr = newFromFile(config); if (ptr == 0) throw new IllegalArgumentException("couldn't open the voice"); }
    public GeneratedAudio generate(String text, int sid, float speed) { return generateImpl(ptr, text, sid, speed); }
    public void release() { if (ptr != 0) delete(ptr); ptr = 0; }
    private native void delete(long ptr);
    private native GeneratedAudio generateImpl(long ptr, String text, int sid, float speed);
    private native long newFromFile(OfflineTtsConfig config);
}
