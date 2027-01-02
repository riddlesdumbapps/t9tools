package com.t9tools.podbooth;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import androidx.media3.common.*;
import androidx.media3.common.audio.*;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.audio.*;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.metadata.id3.*;
import java.util.*;

/** The player engine, on Google's Media3. */
final class Exo implements Engine, androidx.media3.common.Player.Listener {
    private final ExoPlayer x; private final Engine.Listener to; private final Chain chain = new Chain(); private final Context c;
    Exo(Context c, Engine.Listener to) {
        this.c = c; this.to = to;
        RenderersFactory f = new RenderersFactory() { @Override public Renderer[] createRenderers(Handler h, androidx.media3.exoplayer.video.VideoRendererEventListener v, AudioRendererEventListener a, androidx.media3.exoplayer.text.TextOutput t, androidx.media3.exoplayer.metadata.MetadataOutput m) {
            return new Renderer[]{new MediaCodecAudioRenderer(c, androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT, h, a, new DefaultAudioSink.Builder(c).setAudioProcessorChain(chain).build()), new androidx.media3.exoplayer.metadata.MetadataRenderer(m, h.getLooper())};
        } };
        x = new ExoPlayer.Builder(c, f).setWakeMode(C.WAKE_MODE_NETWORK).setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(60000, 180000, 1500, 4000).setBackBuffer(20000, false).build()).build();
        x.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), false); x.addListener(this);
    }
    @Override public void open(String uri, long pos, boolean play) {
        DefaultHttpDataSource.Factory h = new DefaultHttpDataSource.Factory().setUserAgent(Net.NAME).setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(30000);
        DataSource.Factory d = new DefaultDataSource.Factory(c, h); x.setMediaSource(new ProgressiveMediaSource.Factory(d, new DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)).createMediaSource(MediaItem.fromUri(uri.startsWith("/") ? Uri.fromFile(new java.io.File(uri)) : Uri.parse(uri))), pos); x.setPlayWhenReady(play); x.prepare();
    }
    @Override public void play() { if (x.getPlaybackState() == ExoPlayer.STATE_IDLE) x.prepare(); x.play(); } @Override public void pause() { x.pause(); } @Override public void seek(long p) { x.seekTo(Math.max(0, p)); }
    @Override public long position() { return x.getCurrentPosition(); } @Override public long length() { long d = x.getDuration(); return d == C.TIME_UNSET ? 0 : d; }
    @Override public void speed(float s) { x.setPlaybackSpeed(s); } @Override public void voice(int l) { chain.voice.boost(l); } @Override public void loud(float v) { x.setVolume(v); } @Override public void levels(float[] l) { chain.voice.levels(l); }
    @Override public void gaps(int l) { boolean was = chain.gaps > 0; if (chain.gaps == l) return; chain.gaps = l; if (was && l > 0) x.setSkipSilenceEnabled(false); x.setSkipSilenceEnabled(l > 0); }
    @Override public void release() { x.removeListener(this); x.release(); }

    @Override public void onPlaybackStateChanged(int s) { if (s == ExoPlayer.STATE_READY) to.ready(); else if (s == ExoPlayer.STATE_BUFFERING) to.waiting(true); else if (s == ExoPlayer.STATE_ENDED) to.ended(); }
    @Override public void onPlayerError(PlaybackException e) { to.failed(e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED || e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT || e.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED); }
    /** Parts written in the sound file itself (ID3 chapters). */
    @Override public void onTracksChanged(Tracks t) {
        List<Player.Part> l = new ArrayList<>(); for (Tracks.Group g : t.getGroups()) for (int i = 0; i < g.length; i++) { Metadata m = g.getTrackFormat(i).metadata; if (m == null) continue; for (int k = 0; k < m.length(); k++) if (m.get(k) instanceof ChapterFrame) { ChapterFrame f = (ChapterFrame) m.get(k); String n = ""; for (int s = 0; s < f.getSubFrameCount(); s++) if (f.getSubFrame(s) instanceof TextInformationFrame && f.getSubFrame(s).id.equals("TIT2")) { TextInformationFrame q = (TextInformationFrame) f.getSubFrame(s); if (!q.values.isEmpty()) n = q.values.get(0); } l.add(new Player.Part(f.startTimeMs, n)); } }
        if (l.size() > 1) { Collections.sort(l, (a, b) -> Long.compare(a.at, b.at)); to.chapters(l); }
    }
    /** Our own sound steps: louder voices, then shorter gaps, then speed. */
    private static final class Chain implements AudioProcessorChain {
        final Voice voice = new Voice(); int gaps; private final androidx.media3.common.audio.SonicAudioProcessor speed = new androidx.media3.common.audio.SonicAudioProcessor();
        private final SilenceSkippingAudioProcessor[] quiet = {new SilenceSkippingAudioProcessor(900000, .35f, 700000, 10, (short) 700), new SilenceSkippingAudioProcessor(500000, .25f, 400000, 8, (short) 900), new SilenceSkippingAudioProcessor(200000, .2f, 180000, 5, (short) 1100)};
        @Override public AudioProcessor[] getAudioProcessors() { return new AudioProcessor[]{voice, quiet[0], quiet[1], quiet[2], speed}; }
        @Override public PlaybackParameters applyPlaybackParameters(PlaybackParameters p) { speed.setSpeed(p.speed); speed.setPitch(p.pitch); return p; }
        @Override public boolean applySkipSilenceEnabled(boolean on) { for (int i = 0; i < 3; i++) quiet[i].setEnabled(on && gaps == i + 1); return on; }
        @Override public long getMediaDuration(long played) { return speed.isActive() ? speed.getMediaDuration(played) : played; }
        @Override public long getSkippedOutputFrameCount() { return quiet[0].getSkippedFrames() + quiet[1].getSkippedFrames() + quiet[2].getSkippedFrames(); }
    }
}
