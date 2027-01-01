package com.t9tools.tapedeck;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.util.concurrent.*;

/**
 * The 3D picture: a row of cassette jackets on a glossy floor, and the tape that comes out of one.
 * Everything is measured in millimetres, like a real cassette. The screen is always seen as 480 x 854 "dots" (W, H) and scaled to fit.
 * The app sets what it wants (go, open, side) from the main thread; frame() moves towards it on the drawing thread.
 */
final class Scene {
    static final String[] ATTRS = {"aPos", "aNormal", "aUv", "aColour"};
    static final float W = 480, H = 854, MM = 207 / H;
    private static final float FOV = (float) Math.toRadians(26), EYE = (float) (103.5 / Math.tan(Math.toRadians(13))), PI = (float) Math.PI;
    static final float BROWSE_FLOOR = 537, PLAY_FLOOR = 410, OUT = 1.09f;     // a tape that is out is a little larger than life, to fill the width of the screen

    // ---- what the app asks for
    private volatile List<Album> albums = new ArrayList<Album>();
    private volatile double want; private volatile boolean swap, wantOpen, spinning, paused; private volatile int wantSide; private volatile float wound = .02f, windSpeed = 1, openSeconds = 1.35f;
    private volatile boolean jump = true, turnNow, refresh; private final float[] levels = new float[22]; private volatile boolean bars;
    interface Ears { void landed(); void ask(); }
    Ears ears;

    // ---- where things are now
    private double sel, vel; private float open, flip, turn; private boolean told; private int flipTo; private double opened;
    private final float[] shown = new float[22];

    void albums(List<Album> l) { albums = l; refresh = true; ask(); }
    /** Goes to a tape; the row is a ring when there are enough tapes, so the number can be below 0 or past the end. */
    void go(double i, boolean now) { want = i; if (now) jump = true; ask(); }
    /** Comes in from `from` and comes to rest at `to`, for changing to another shelf. */
    void slide(double from, double to) { start = from; want = to; jump = true; ask(); }
    private volatile double start = Double.NaN;
    /** The songs of this tape changed, so print them as they are now. */
    void reprint(Album a) { orders.remove(a.key()); ask(); }
    void open(boolean on, int side) { if (on && !wantOpen) { wantSide = side; turnNow = true; } wantOpen = on; ask(); }
    /** Puts the tape away, goes to another one and takes that out. */
    void swap(double i, int side) { swap = true; want = i; wantSide = side; turnNow = true; wantOpen = true; ask(); }
    /** The songs in the order they will play, so the print on the tape is true when the songs are mixed. */
    void order(Album a, List<Album.Song> l) { if (!l.equals(orders.get(a.key()))) { orders.put(a.key(), new ArrayList<Album.Song>(l)); ask(); } }
    private final Map<String, List<Album.Song>> orders = new ConcurrentHashMap<String, List<Album.Song>>();
    void side(int s) { wantSide = s; ask(); }
    /** How much of the tape has gone from the left reel to the right one as seen from side A, and how fast the reels turn (minus is backwards). */
    void reels(boolean on, float part, float speed) { part = Math.max(0, Math.min(1, part)); if (!on && !spinning && Math.abs(part - wound) < .0005f) return; spinning = on; wound = part; windSpeed = speed; ask(); }     // a tape that stands still isn't drawn again
    void levels(float[] v) { synchronized (levels) { if (v == null) Arrays.fill(levels, 0); else System.arraycopy(v, 0, levels, 0, 22); bars = v != null; } }
    /** Light bars under the tape, or not when it's only out to look at. */
    void meters(boolean on) { if (meters != on) { meters = on; ask(); } }
    private volatile boolean meters = true; private float metersIn = 1;
    void quick(boolean on) { openSeconds = on ? .55f : 1.35f; }
    void pause(boolean on) { paused = on; if (!on) ask(); }
    /** How far out of its case the tape is, 0 to 1. */
    float opened() { return open; }
    boolean isOpen() { return wantOpen; }
    private void ask() { if (ears != null) ears.ask(); }

    static boolean ring(int n) { return n >= 10; }
    static int at(long i, int n) { return n == 0 ? 0 : (int) (((i % n) + n) % n); }

    // ---------------------------------------------------------------- shapes and shaders
    private static final class Shape { int v, i, n; }
    private final Map<String, Shape> shapes = new HashMap<String, Shape>();
    private Shape square, block, disc, front2, liner, guts, strip, body, face, paper, trap, fittings, pack, core, hub, spindle, glass, front, inner, spineL, spineR, back, lidGloss, baseGloss, quad;
    private Gl gl; private final Context c; final Art art; private int prog, bgProg, eqProg, woundTex;
    private int uMvp, uModel, uCol, uMode, uSheen, uFloor, uTexOn, uSkin; private int bFloor, bGlow, bPlay, bView, eRect, eLevels, eAlpha, eView; private int vx, vy, vw, vh; private float vk;
    private final float[] proj = new float[16], view = new float[16], vp = new float[16], m1 = new float[16], m2 = new float[16], m3 = new float[16], mvp = new float[16];
    Scene(Context x, Art a) { c = x; art = a; }

    private static final String VS = "uniform mat4 uMvp,uModel;attribute vec3 aPos;attribute vec3 aNormal;attribute vec2 aUv;attribute vec4 aColour;varying vec3 vN,vP;varying vec2 vT,vO;varying vec3 vC;"
        + "void main(){vO=aPos.xy/256.0;vec4 p=vec4(aPos/256.0,1.0);gl_Position=uMvp*p;vP=(uModel*p).xyz;vN=mat3(uModel[0].xyz,uModel[1].xyz,uModel[2].xyz)*aNormal;vT=aUv/16384.0;vC=aColour.rgb;}";
    /**
     * Lit like a dark room with a pink light strip on the left, a blue one on the right and a soft white one overhead.
     * uSkin.x: how solid it is, uSkin.y: how grainy, uSkin.z: 1 for print, where only the ink is solid.
     * uMode 0: paper and plastic. 1: only the reflections, for clear plastic. uFloor.x: the floor's height, uFloor.y: 1 while drawing the mirror image, uFloor.w: when below 0, nothing is drawn above this height + 500.
     */
    private static final String FS_TOP = "precision highp float;uniform sampler2D uTex;uniform vec4 uCol;uniform float uMode,uTexOn;uniform vec4 uSheen,uFloor,uSkin;varying vec3 vN,vP;varying vec2 vT,vO;varying vec3 vC;"
        + "float strip(vec3 r,vec3 o,vec3 u,float w,float h,float s){vec3 n=normalize(o);float d=dot(r,n);if(d<=.02)return 0.0;vec3 q=r*(length(o)/d)-o;float a=dot(q,u);vec3 v=cross(n,u);float b=dot(q,v);return smoothstep(w+s,w-s*.6,abs(a))*smoothstep(h+s,h-s*.6,abs(b));}";
    /** What shiny things reflect in each look: neon tubes, a warm lamp, or a big window. */
    private static final String[] ROOM = {
        "vec3 room(vec3 r,float s){return vec3(1.0,.25,.62)*2.2*strip(r,vec3(-70.,20.,40.),normalize(vec3(40.,0.,70.)),9.,62.,s)+vec3(.2,.82,1.)*2.0*strip(r,vec3(75.,20.,30.),normalize(vec3(-30.,0.,75.)),8.,62.,s)+vec3(1.)*1.3*strip(r,vec3(0.,95.,-10.),vec3(1.,0.,0.),62.,9.,s)+vec3(.035,.02,.07)*(1.0+r.y);}",
        "vec3 room(vec3 r,float s){return vec3(1.,.86,.68)*1.7*strip(r,vec3(-50.,75.,60.),normalize(vec3(60.,0.,50.)),42.,28.,s)+vec3(1.,.66,.36)*1.3*strip(r,vec3(80.,10.,45.),normalize(vec3(-45.,0.,80.)),9.,52.,s)+vec3(.05,.03,.018)*(1.0+r.y);}",
        "vec3 room(vec3 r,float s){return vec3(1.)*1.3*strip(r,vec3(-60.,80.,55.),normalize(vec3(55.,0.,60.)),48.,36.,s)+vec3(1.,.97,.92)*1.0*strip(r,vec3(90.,0.,40.),normalize(vec3(-40.,0.,90.)),14.,70.,s)+vec3(.12,.125,.13)*(1.0+r.y);}"};
    private static final String[] KEY = {"vec3(-.125,.376,.918)", "vec3(-.300,.567,.767)", "vec3(-.340,.520,.783)"}, LIGHT = {
        "vec3(.36,.34,.40)+vec3(.66,.655,.63)*k+vec3(.24,.10,.20)*max(-n.x,0.)+vec3(.10,.24,.32)*max(n.x,0.)+vec3(.12)*max(n.y,0.)",
        "vec3(.41,.375,.34)+vec3(.79,.75,.69)*k+vec3(.10,.06,.03)*max(n.x,0.)",
        "vec3(.60,.61,.64)+vec3(.49,.47,.44)*k"};
    private static String fs(int look) { return FS_TOP + ROOM[look]
        + "void main(){if(uFloor.w<0.&&vP.y>uFloor.w+500.)discard;vec3 n=normalize(vN);vec3 e=normalize(vec3(0.,0.," + EYE + ")-vP);if(uFloor.y>.5)e=normalize(vec3(0.,2.0*uFloor.x," + EYE + ")-vP);if(uMode<.5&&dot(n,e)<0.)n=-n;"
        + "vec3 r=reflect(-e,n);float f=.04+.96*pow(1.-max(dot(n,e),0.),5.);vec3 o;float al=1.;"
        + "if(uMode>.5){o=room(r,uSheen.y)*(f*uSheen.x+.03);if(n.z>.3&&uSheen.z<.5){float g=vP.x*.7+vP.y*.45-n.x*150.+uSheen.w;o+=vec3(.055,.05,.07)*(smoothstep(15.,13.,abs(g-14.))+smoothstep(4.,3.,abs(g+8.)));}}"
        + "else{vec4 t=texture2D(uTex,vT,-.6);vec3 b=mix(uCol.rgb*vC,t.rgb,uTexOn);al=mix(uSkin.x,t.a*uSkin.x,uSkin.z*uTexOn);if(uSkin.x<1.&&uSkin.z<.5){float q=1.-max(dot(n,e),0.);al+=(1.-al)*.75*q*q;}b*=1.+(fract(sin(dot(floor(vO*5.),vec2(12.9898,78.233)))*43758.5453)-.5)*uSkin.y;float k=max(dot(n," + KEY[look] + "),0.);"
        + "vec3 l=" + LIGHT[look] + ";"
        + "vec3 hv=normalize(e+" + KEY[look] + ");o=b*l*uCol.a*(uSkin.z>.5?uSkin.x:al)+(room(r,uSheen.y)*(f*uSheen.x)+vec3(uSheen.z*pow(max(dot(n,hv),0.),uSheen.w)))*al;}"
        + "if(uFloor.y>.5){float d=max(vP.y-uFloor.x,0.);float a=uFloor.z*exp(-d/26.);o=uMode>.5?o*a:mix(vec3(.031,.016,.078)*al,o,a);}"
        + "gl_FragColor=vec4(o,al);}"; }
    private static final String FLAT_VS = "attribute vec3 aPos;void main(){gl_Position=vec4(aPos/256.0,1.0);}";
    private static final String BG_TOP = "precision highp float;uniform vec4 uView,uGlow,uOne,uTwo;uniform float uFloorY,uPlay;"
        + "float noise(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}"
        + "void main(){vec2 p=(gl_FragCoord.xy-uView.xy)/uView.z;p.y=854.-p.y;vec3 c;";
    private static final String[] BG = {"float f=uFloorY;if(p.y<f){float t=p.y/f;c=t<.64?mix(vec3(.039,.02,.125),vec3(.102,.039,.235),t/.64):mix(vec3(.102,.039,.235),mix(vec3(.29,.078,.4),vec3(.227,.07,.345),uPlay),(t-.64)/.36);}else c=vec3(.031,.016,.078);"
        + "vec2 q=(p-vec2(240.,f-4.))/vec2(420.,250.);float g=max(0.,1.-length(q)/.7);c=mix(c,uGlow.rgb,uGlow.a*g*(p.y<f?1.:.35*exp(-(p.y-f)/60.)));",
        // a dim room with a lamp on the wall
        "c=mix(vec3(.37,.205,.10),vec3(.07,.034,.017),smoothstep(0.,1.,length((p-vec2(200.,190.))/vec2(360.,330.))));",
        // flat paper shapes on a colour that suits the album
        "c=mix(uGlow.rgb+.045,uGlow.rgb-.015,p.y/854.);c=mix(c,vec3(1.),.32*smoothstep(1.,-1.,length(p-vec2(62.,128.))-76.));"
        + "float zx=clamp(p.x,338.,462.),z=abs(mod(zx-338.,41.4)-20.7)/20.7*26.+66.;if(p.x>332.&&p.x<468.)c=mix(c,uOne.rgb,.75*smoothstep(1.,-1.,abs(p.y-z)*.62-3.6));"
        + "c=mix(c,uTwo.rgb,.6*smoothstep(1.,-1.,length(p-vec2(20.,738.))-46.));c=mix(c,uOne.rgb,.6*smoothstep(1.,-1.,length(p-vec2(462.,822.))-66.));"};
    private static final String BG_END = "gl_FragColor=vec4(c+(noise(gl_FragCoord.xy)-.5)/200.,1.);}";
    private static final String EQ_VS = "uniform vec4 uRect;attribute vec3 aPos;varying vec2 vQ;void main(){vec2 q=aPos.xy/512.0+.5;vQ=q;vec2 p=uRect.xy+q*uRect.zw;gl_Position=vec4(p.x/240.-1.,1.-p.y/427.,0.,1.);}";
    private static final String[] BARS = {"j>9.5?vec3(1.,.31,.525):j>6.5?vec3(.784,.42,1.):vec3(.208,.84,1.)", "vec3(1.)", "j>9.5?vec3(.93,.56,.16):j>6.5?vec3(.85,.25,.31):vec3(.137,.133,.169)"}, UNLIT = {"vec4(.075,.06,.115,1.)", "vec4(0.)", "vec4(.42,.42,.42,.42)"};
    private static String eq(int look) { return "precision highp float;uniform float uLevels[22];uniform float uAlpha;varying vec2 vQ;"
        + "void main(){float x=vQ.x*22.;float i=floor(x);float y=(1.-vQ.y)*12.;float j=floor(y);vec2 f=vec2(fract(x),fract(y));if(f.x<.1||f.x>.9||f.y<.14||f.y>.86)discard;"
        + "float v=0.;for(int k=0;k<22;k++)if(float(k)==i)v=uLevels[k];float on=step(j+.5,v*12.);"
        + "vec3 c=" + BARS[look] + ";gl_FragColor=mix(" + UNLIT[look] + ",vec4(c,1.),on)*uAlpha;}"; }

    // ---------------------------------------------------------------- looks
    static final int MIDNIGHT = 0, HIFI = 1, DAYLIGHT = 2;
    private volatile int wantLook; private int look = -1, shadowTex, woodTex, metalTex, meterTex, bOne, bTwo; private final float[] tint = new float[9]; private boolean tinted; private float plate; private volatile float plateSeen;
    void theme(int t) { wantLook = t; refresh = true; ask(); }
    /** How far the Hi-Fi's metal front has come up behind the tape, 0 to 1. */
    float plate() { return wantLook == HIFI ? plateSeen : 1; }
    private void dress(int t) {
        look = t; prog = gl.program(VS, fs(t)); uMvp = gl.uniform(prog, "uMvp"); uModel = gl.uniform(prog, "uModel"); uCol = gl.uniform(prog, "uCol"); uMode = gl.uniform(prog, "uMode"); uSheen = gl.uniform(prog, "uSheen"); uFloor = gl.uniform(prog, "uFloor"); uTexOn = gl.uniform(prog, "uTexOn"); uSkin = gl.uniform(prog, "uSkin");
        bgProg = gl.program(FLAT_VS, BG_TOP + BG[t] + BG_END); bFloor = gl.uniform(bgProg, "uFloorY"); bGlow = gl.uniform(bgProg, "uGlow"); bPlay = gl.uniform(bgProg, "uPlay"); bView = gl.uniform(bgProg, "uView"); bOne = gl.uniform(bgProg, "uOne"); bTwo = gl.uniform(bgProg, "uTwo");
        eqProg = gl.program(EQ_VS, eq(t)); eRect = gl.uniform(eqProg, "uRect"); eLevels = gl.uniform(eqProg, "uLevels"); eAlpha = gl.uniform(eqProg, "uAlpha");
        if (t != MIDNIGHT && shadowTex == 0) shadowTex = gl.texture(Art.shadow()); if (t == HIFI && woodTex == 0) { woodTex = gl.texture(Art.wood()); metalTex = gl.texture(Art.metal()); meterTex = gl.texture(art.meters()); } tinted = false;
    }

    void created(Gl g) {
        gl = g; shapes.clear(); slots.clear(); label.clear();
        look = -1; shadowTex = woodTex = 0;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(c.getAssets().open("shapes.bin")))) {
            byte[] h = new byte[24];
            while (true) {
                int first = in.read(); if (first < 0) break; h[0] = (byte) first; in.readFully(h, 1, 23);
                ByteBuffer q = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN); String n = new String(h, 0, 16, "US-ASCII").trim(); int nv = q.getInt(16), ni = q.getInt(20);
                Shape s = new Shape(); s.n = ni; s.v = gl.buffer(false, direct(in, nv * 20), nv * 20); s.i = gl.buffer(true, direct(in, ni * 2), ni * 2); shapes.put(n, s);
            }
        } catch (IOException e) { throw new RuntimeException(e); }
        ByteBuffer v = ByteBuffer.allocateDirect(80).order(ByteOrder.nativeOrder()); int[][] p = {{-256, -256}, {256, -256}, {256, 256}, {-256, 256}};
        for (int[] x : p) { v.putShort((short) x[0]).putShort((short) x[1]).putShort((short) 0); v.position(v.position() + 14); } v.flip();
        ByteBuffer ib = ByteBuffer.allocateDirect(12).order(ByteOrder.nativeOrder()); for (int x : new int[]{0, 1, 2, 0, 2, 3}) ib.putShort((short) x); ib.flip();
        quad = new Shape(); quad.v = gl.buffer(false, v, 80); quad.i = gl.buffer(true, ib, 12); quad.n = 6;
        square = shapes.get("square"); block = shapes.get("block"); disc = shapes.get("disc"); front2 = shapes.get("plate"); liner = shapes.get("liner"); guts = shapes.get("guts"); strip = shapes.get("strip"); body = shapes.get("body"); face = shapes.get("face"); paper = shapes.get("paper"); trap = shapes.get("trap"); fittings = shapes.get("fittings"); pack = shapes.get("pack"); core = shapes.get("core"); hub = shapes.get("hub"); spindle = shapes.get("spindle"); glass = shapes.get("glass");
        front = shapes.get("front"); inner = shapes.get("inner"); spineL = shapes.get("spineL"); spineR = shapes.get("spineR"); back = shapes.get("back"); lidGloss = shapes.get("lidGloss"); baseGloss = shapes.get("baseGloss");
        woundTex = gl.texture(Art.wound());
        M4.perspective(proj, FOV, W / H, 10, 1500); M4.identity(view); view[14] = -EYE; M4.mul(vp, proj, view);
    }
    private static ByteBuffer direct(DataInputStream in, int n) throws IOException { byte[] b = new byte[n]; in.readFully(b); ByteBuffer d = ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder()); d.put(b); d.flip(); return d; }
    /** Where the 480 x 854 picture sits on this screen: {left, top, size of one dot}. A screen that is a little short loses the bottom, where the soft key labels would be. */
    static float[] fit(int w, int h) { float k = Math.min(w / W, h >= w * 1.6f ? 9e9f : h / H); return new float[]{(w - W * k) / 2, 0, k}; }
    void size(int w, int h) { float[] f = fit(w, h); vk = f[2]; vx = Math.round(f[0]); vw = Math.round(W * vk); vh = Math.round(H * vk); vy = h - vh; }

    // ---------------------------------------------------------------- paper for the tapes near the middle, drawn on a second thread
    private static final class Slot { Album a; int version, front, spine; float in; boolean busy, blank; int bg = 0xFF17142A, c1 = 0xFFD8327F, tint = 0xFFE9DCC0, c2 = 0xFFE4A05A; Art.Look look; long used; }
    private static final class Ready { Slot s; Bitmap front, spine, label; String key; Art.Look look; int version; }
    private final Map<String, Slot> slots = new HashMap<String, Slot>(); private final Map<String, Integer> label = new LinkedHashMap<String, Integer>(); private final Set<String> labelBusy = new HashSet<String>();
    private final ConcurrentLinkedQueue<Ready> ready = new ConcurrentLinkedQueue<Ready>(); private long frames;
    private final ThreadPoolExecutor painter = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() { @Override public boolean offer(Runnable r) { return offerFirst(r); } }, new ThreadFactory() { @Override public Thread newThread(Runnable r) { Thread t = new Thread(r, "paper"); t.setPriority(3); return t; } });
    { painter.allowCoreThreadTimeOut(true); }

    private Slot slot(final Album a) {
        Slot s = slots.get(a.key()); if (s == null) { s = new Slot(); s.a = a; s.version = -1; slots.put(a.key(), s); }
        s.used = frames; s.a = a;
        if (s.version != a.version && !s.busy) {
            s.busy = true; final Slot t = s; final int v = a.version;
            painter.execute(new Runnable() { @Override public void run() {
                Ready r = new Ready(); r.s = t; r.version = v; r.look = art.look(a); r.front = art.jacket(a, r.look); r.spine = art.spine(a, r.look); ready.add(r); ask();
            } });
        }
        return s;
    }
    private String key(Album a, List<Album.Song> l, int side) { return a.key() + "|" + a.version + "|" + l.hashCode() + "|" + side + (wantLook == DAYLIGHT ? "|day" : ""); }
    private int label(final Album a, final Slot s, final int side) {
        List<Album.Song> o = orders.get(a.key()); final List<Album.Song> l = o == null ? a.songs : o; final String k = key(a, l, side); Integer t = label.get(k); if (t != null) return t;
        if (s != null && s.look != null && s.version == a.version && labelBusy.add(k)) { final Art.Look look = s.look; final boolean day = wantLook == DAYLIGHT; painter.execute(new Runnable() { @Override public void run() { Ready r = new Ready(); r.key = k; int cut = Album.sideA(l); r.label = art.label(a, look, side, side == 0 ? l.subList(0, cut) : l.subList(cut, l.size()), day); ready.add(r); ask(); } }); }
        return 0;
    }
    /** At most one picture a frame goes to the graphics chip, so moving stays smooth. */
    private boolean upload() {
        Ready r = ready.poll(); if (r == null) return false;
        if (r.label != null) {
            labelBusy.remove(r.key); Integer old = label.put(r.key, gl.texture(r.label)); if (old != null) gl.deleteTexture(old); r.label.recycle();
            Iterator<Map.Entry<String, Integer>> it = label.entrySet().iterator(); while (label.size() > 8 && it.hasNext()) { Map.Entry<String, Integer> e = it.next(); if (!e.getKey().equals(r.key)) { gl.deleteTexture(e.getValue()); it.remove(); } }
        } else {
            Slot s = r.s; s.busy = false;
            if (slots.get(s.a.key()) == s) {
                boolean had = s.front != 0; if (had) { gl.deleteTexture(s.front); gl.deleteTexture(s.spine); }
                s.front = gl.texture(r.front); s.spine = gl.texture(r.spine); s.version = r.version; s.look = r.look; s.blank = r.look.blank; s.bg = r.look.blank ? r.look.ink : r.look.bg; s.c1 = r.look.c1; s.c2 = r.look.c2; s.tint = Art.tint(r.look); if (!had) s.in = 0;
            }
            r.front.recycle(); r.spine.recycle();
        }
        return true;
    }
    private void forget() { for (Iterator<Slot> it = slots.values().iterator(); it.hasNext(); ) { Slot s = it.next(); if (!s.busy && s.used < frames - 60 && slots.size() > 13) { if (s.front != 0) { gl.deleteTexture(s.front); gl.deleteTexture(s.spine); } it.remove(); } } }

    // ---------------------------------------------------------------- one picture
    private static float clamp(float x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
    private static float ss(float a, float b, float x) { x = clamp((x - a) / (b - a)); return x * x * (3 - 2 * x); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float y(float dots) { return (H / 2 - dots) * MM; }

    /** Moves everything on by dt seconds and draws it. True while something is still moving. */
    boolean frame(float dt) {
        frames++; dt = Math.min(dt, .05f); List<Album> l = albums; int n = l.size(); if (look != wantLook) dress(wantLook); boolean busy = upload(); if (refresh) { refresh = false; busy = true; }
        if (jump) { jump = false; double f = start; start = Double.NaN; sel = Double.isNaN(f) ? want : f; vel = 0; }
        int steps = Math.max(1, (int) Math.ceil(dt / .004f)); float h = dt / steps; double far = Math.abs(want - sel);
        if (far > 7 && open == 0) sel = want - Math.signum(want - sel) * 7;      // a long jump only shows its last few tapes
        // the row waits until the tape is back in its case
        if (open == 0) for (int i = 0; i < steps; i++) { double a = (want - sel) * 150 - vel * 23; vel += a * h; sel += vel * h; }
        if (Math.abs(want - sel) < .0008 && Math.abs(vel) < .01) { sel = want; vel = 0; } else busy = true;
        long mid = Math.round(sel); Album cur = n == 0 ? null : l.get(at(mid, n)); Slot cs = cur == null ? null : slot(cur);
        // the labels are drawn ahead of time, once the row has come to rest
        boolean ok = cs != null && (sel == want || wantOpen || open > 0) && label(cur, cs, 0) != 0 & label(cur, cs, 1) != 0;
        if (turnNow && open == 0) { flip = flipTo = wantSide; turnNow = false; }
        if ((flipTo & 1) != wantSide && open > 0 && !swap) flipTo++;
        if (flip != flipTo) { flip = Math.min(flipTo, flip + dt / .7f); busy = true; }
        boolean elsewhere = Math.abs(want - sel) > .5; if (open == 0) swap = false;
        if (wantOpen && !swap && !(open > 0 && elsewhere)) { if (open == 0 && opened < 1.2) opened += dt; if (open < 1) { busy = true; if (open > 0 || sel == want && (ok || opened > 1.1)) open = Math.min(1, open + dt / openSeconds); } if (open == 1 && !told) { told = true; if (ears != null) ears.landed(); } }
        else { told = false; opened = 0; if (open > 0) { open = Math.max(0, open - dt / (openSeconds * (elsewhere ? .4f : .7f))); busy = true; } }
        if (spinning) turn += dt * windSpeed;
        boolean moving = false; synchronized (levels) { for (int i = 0; i < 22; i++) { float w = spinning && bars ? levels[i] : 0, d = w - shown[i]; shown[i] = d > 0 ? w : Math.max(w, shown[i] - dt * 1.7f); if (shown[i] > .01f) moving = true; } }
        float to = meters ? 1 : 0; if (open < .8f) metersIn = to; else if (metersIn != to) { metersIn = to > metersIn ? Math.min(1, metersIn + dt * 4) : Math.max(0, metersIn - dt * 6); busy = true; }
        boolean up = look == HIFI && meters && (open > .6f && wantOpen); if (look != HIFI) plate = 0; else if (up && plate < 1) { plate = Math.min(1, plate + dt * 1.8f); busy = true; } else if (!up && plate > 0) { plate = Math.max(0, plate - dt * 2.6f); busy = true; } plateSeen = plate;
        if (look == DAYLIGHT && cs != null && cs.front != 0) { int[] c = {cs.tint, cs.c1, cs.c2}; for (int i = 0; i < 9; i++) { float w = (c[i / 3] >> 16 - i % 3 * 8 & 255) / 255f, d = w - tint[i]; if (!tinted) tint[i] = w; else if (Math.abs(d) > .003f) { tint[i] += d * Math.min(1, dt * 6); busy = true; } } tinted = true; }
        draw(l, n, mid, cs); if (frames % 30 == 0) forget();
        calm = !(busy || !ready.isEmpty() || fading);
        return !paused && (!calm || spinning && open > 0 || moving && open > 0);
    }
    private boolean fading;
    /** Only the reels and the light bars are moving, which needs fewer pictures a second. */
    boolean calm;
    private final float[] cp = new float[6];

    private void draw(List<Album> l, int n, long mid, Slot cs) {
        float o = open, lidA = ss(.05f, .34f, o), lift = ss(.26f, .62f, o), roll = ss(.42f, .84f, o), away = ss(.46f, .86f, o), fl = mix(BROWSE_FLOOR, PLAY_FLOOR, ss(.6f, 1, o));
        fading = false; gl.viewport(vx, vy, vw, vh); gl.clear(); gl.cull(false); gl.glow(false);
        // the room
        gl.depth(false, false); gl.use(bgProg); gl.set(bView, vx, vy, vk, 0); gl.set(bFloor, fl); float pl = ss(.5f, 1, o); gl.set(bPlay, pl);
        int g = Art.mix(0xFFBE32AA, cs == null ? 0xFFBE32AA : cs.c1, pl); gl.set(bGlow, (g >> 16 & 255) / 255f, (g >> 8 & 255) / 255f, (g & 255) / 255f, .55f);
        boolean day = look == DAYLIGHT; if (day) { if (tinted) { gl.set(bGlow, tint[0], tint[1], tint[2], 1); gl.set(bOne, tint[3], tint[4], tint[5], 1); gl.set(bTwo, tint[6], tint[7], tint[8], 1); } else { gl.set(bGlow, .91f, .86f, .75f, 1); gl.set(bOne, .9f, .45f, .4f, 1); gl.set(bTwo, .95f, .75f, .4f, 1); } }
        shape(quad); if (look == HIFI) { rack(l, n, mid, cs); return; }
        if (n == 0) return;
        gl.use(prog); gl.depth(true, true); gl.cull(true); float jy = y(day ? 325 : 312), ty = y(252);
        if (day && cs != null) shadows(l, n, mid, o, jy, ty, lift, roll);
        for (int pass = 0; pass < 2; pass++) {      // solid things first, then the clear plastic on top
            if (pass == 1) { gl.glow(true); gl.depth(true, false); }
            for (int q = 0; q < 11; q++) {
                long i = mid + (q == 0 ? 0 : (q + 1) / 2 * (q % 2 == 1 ? 1 : -1)); if (!ring(n) && (i < 0 || i >= n)) continue; if (n > 1 && q >= n && ring(n)) continue;
                float d = (float) (i - sel), ad = Math.abs(d), sg = Math.signum(d); if (ad > 4.6f) continue; boolean now = i == mid; if (now ? o > .88f : o > .7f) continue;
                Slot s = slot(l.get(at(i, n))); if (pass == 0 && s.front != 0 && s.in < 1) { s.in = Math.min(1, s.in + .09f); fading = true; }
                float k = Math.min(ad, 1), e = k * k * (3 - 2 * k), out = Math.max(0, ad - 1);
                cp[0] = sg * (e * 42 + out * 11.5f) + (now ? 0 : sg * o * 90); cp[1] = jy; cp[2] = -e * 34 - out * 7; cp[3] = 0; cp[4] = -sg * e * 1.16f; cp[5] = 0;
                if (now && o > 0) { cp[1] -= away * away * 175; cp[0] -= away * 14; cp[5] = away * .25f; cp[4] += lidA * .18f; }
                if (day) { cp[0] = sg * (e * 47 + out * 30 + (now ? 0 : o * 110)) - (now ? away * 14 : 0); cp[1] -= e * 3.5f + out * 4; cp[2] = -e * 22 - out * 14; cp[4] = -sg * e * .42f + (now ? lidA * .18f : 0); cp[5] -= sg * (e * .075f + out * .05f); }
                float dim = day ? 1 : 1 - .10f * e - .06f * out; boolean mirror = !day && !(now && o > .3f);
                jacket(s, now ? -lidA * 2.15f : 0, dim, pass, 0, jy - 54.5f);
                if (mirror) jacket(s, now ? -lidA * 2.15f : 0, dim, pass, 1 - ss(.45f, .7f, o), jy - 54.8f);
            }
            if (cs != null && o > .01f) {
                float a = flip - (float) Math.floor(flip), fp = a * a * (3 - 2 * a), over = (float) Math.sin(fp * PI) * 42;
                cp[0] = 0; cp[1] = mix(jy + lift * 10, ty, roll); cp[2] = mix(-2.4f, 8, lift) + (float) Math.sin(roll * PI) * 22 + over; cp[3] = mix(0, .05f, ss(.72f, 1, o)); cp[4] = mix(lidA * .18f, 0, lift) + ((float) Math.floor(flip) + fp) * PI; cp[5] = mix(PI / 2, 0, roll);
                float big = mix(mix(.985f, 1, lift), OUT, roll); tape(cs, big, pass, 0, 0, o); if (o > .86f && !day) tape(cs, big, pass, ss(.86f, 1, o) * .42f, ty - 38.5f, o);
            }
        }
        gl.glow(false); gl.cull(false);
        if (o > .8f && metersIn > 0) { gl.use(eqProg); gl.depth(false, false); gl.through(true); gl.set(eRect, 24, 512, 432, 108); gl.floats(eLevels, shown); gl.set(eAlpha, ss(.8f, 1, o) * metersIn); shape(quad); gl.through(false); }
    }
    // ---- the Daylight look: soft shadows on the wall
    private void shade(float x, float y, float z, float w, float h, float turn, float dark) {
        gl.set(uMode, 0); gl.set(uSheen, 0, 1, 0, 1); gl.set(uSkin, dark, 0, 1, 0); gl.set(uTexOn, 1); gl.bindTexture(shadowTex); colour(0xFFFFFFFF, 1); M4.pose(m2, x, y, z, 0, 0, turn, w / .7f, h / .7f, 1); put(square, m2, 0, 0);
    }
    private void shading(boolean on) { gl.depth(true, !on); gl.through(on); if (!on) { gl.set(uSkin, 1, 0, 0, 0); gl.set(uTexOn, 0); } }
    private void shadows(List<Album> l, int n, long mid, float o, float jy, float ty, float lift, float roll) {
        start(0, 0); shading(true);
        for (int q = 4; q >= 0; q--) {
            long i = mid + (q == 0 ? 0 : (q + 1) / 2 * (q % 2 == 1 ? 1 : -1)); if (!ring(n) && (i < 0 || i >= n)) continue; float d = (float) (i - sel), ad = Math.abs(d), sg = Math.signum(d), k = Math.min(ad, 1), e = k * k * (3 - 2 * k), out = Math.max(0, ad - 1);
            boolean now = i == mid; float gone = now ? ss(.40f, .75f, o) : ss(0, .5f, o); if (gone < 1) shade(sg * (e * 47 + out * 30) + 9, jy - 15 - e * 3, -34, 70 - 6 * e, 112, -sg * e * .06f, .26f * (1 - gone));
        }
        float s = ss(.45f, .9f, o); if (s > 0) shade(7, mix(jy, ty, roll) - 10, -14, mix(66, 109, roll), mix(104, 71, roll), 0, .30f * s); shading(false);
    }

    // ---- the Hi-Fi look: a wooden rack of tapes, a table, and a metal deck with two needles
    private void rack(List<Album> l, int n, long mid, Slot cs) {
        float o = open, lift = ss(.26f, .62f, o), roll = ss(.42f, .84f, o), away = ss(.40f, .84f, o), land = ss(.72f, 1, o), slide = ss(.30f, .78f, o), jy = y(239), ty = y(252); gl.use(prog); gl.depth(true, true); gl.cull(true); start(0, 0);
        float a = flip - (float) Math.floor(flip), fp = a * a * (3 - 2 * a), over = (float) Math.sin(fp * PI) * 42, up = plate * plate * (3 - 2 * plate);
        gl.set(uMode, 0); gl.set(uSheen, .3f, 40, .03f, 20);
        if (slide > 0) { shading(true); gl.set(uSkin, slide, 0, 1, 0); wood(square, 0, 0, -22, 222, 132, 1, PI / 2, .92f); shading(false); }
        if (slide < 1) {
            float dy = -slide * 125; gl.set(uTexOn, 0); colour(0xFF1E110A, 1); M4.pose(m1, 0, y(640) + dy, -25, 0, 0, 0, 140, 110, 1); put(square, m1, 0, 0);
            wood(block, -60.6f, y(640) + dy, -14, 9, 110, 24, 0, .82f); wood(block, 60.6f, y(640) + dy, -14, 9, 110, 24, 0, .82f);
            wood(block, 0, y(425) + dy, 3, 7.2f, 142, 40, PI / 2, 1); wood(block, 0, y(774) + dy, -4, 16, 142, 26, PI / 2, .9f);
            gl.set(uFloor, 0, 0, 0, y(425) + dy - 500);     // tapes slide up behind the shelf, not above it
            for (int q = 0; q < 7 && n > 0; q++) {
                long i = mid + (q == 0 ? 0 : (q + 1) / 2 * (q % 2 == 1 ? 1 : -1)); if (!ring(n) && (i < 0 || i >= n) || q >= n && ring(n)) continue; float d = (float) (i - sel), f = Math.max(0, 1 - Math.abs(d)); Slot s = slot(l.get(at(i, n))); if (s.front != 0 && s.in < 1) { s.in = Math.min(1, s.in + .09f); fading = true; }
                float cy = y(592) - d * 17.6f - Math.signum(d) * Math.min(Math.abs(d), 1) * 1.2f + dy, z = -14 + f * f * 11; gl.set(uSheen, .5f, 30, 0, 1); gl.set(uTexOn, 0); colour(s.bg, .55f); M4.pose(m1, 0, cy, z, 0, 0, 0, 108.4f, 16, 19); put(block, m1, 0, 0);
                gl.set(uTexOn, s.in); colour(0xFF1B1730, 1); if (s.spine != 0) gl.bindTexture(s.spine); M4.pose(m1, 0, cy, z + 9.7f, 0, 0, 0, 107.6f, 15.4f, 1); put(square, m1, 0, 0);
                gl.glow(true); gl.set(uMode, 1); gl.set(uSheen, 1.6f, 14, 1, 0); M4.pose(m1, 0, cy, z + .3f, 0, 0, PI / 2, 16.6f / 70, 1, 20 / 17f); put(baseGloss, m1, 0, 0); gl.set(uMode, 0); gl.glow(false);
            }
            gl.set(uFloor, 0, 0, 0, 0);
        }
        if (n > 0 && cs != null) {
            float d = (float) (mid - sel), ad = Math.abs(d), pull = 1 - 2 * Math.min(ad, .5f), js = .76f, x0 = -13 + mix(4, 29, pull * pull * (3 - 2 * pull)), tx = mix(x0, 0, roll) + (float) Math.sin(lift * PI) * 6, cy = mix(jy, ty, roll), size = mix(js * .97f, 1.05f, roll);
            shading(true); if (away < 1) shade(-13 - away * 110 + 5, jy - 4, -21, 62, 88, 0, .5f * pull * (1 - away)); if (roll > 0) shade(5, cy - 6 - up * 0, -20, mix(60, 106, roll), mix(90, 69, roll), 0, .55f * roll * (1 - up)); shading(false);
            if (plate > 0) deck(up);
            cp[0] = tx; cp[1] = cy; cp[2] = mix(-6, 8, land) + (float) Math.sin(roll * PI) * 44 + over + (float) Math.sin(plate * PI) * 14 - up * 6; cp[3] = 0; cp[4] = mix(-.12f * pull + d * PI, 0, roll) + ((float) Math.floor(flip) + fp) * PI; cp[5] = mix(PI / 2, 0, roll);
            float[] pose = cp.clone(); tape(cs, size, 0, 0, 0, o);
            float[] box = {-13 - away * 118, jy, 8 - ad * 20, 0, d * PI - .16f * pull, away * .2f}; if (o < .88f) { System.arraycopy(box, 0, cp, 0, 6); boxSize = js; jacket(cs, 0, 1, 0, 0, 0); }
            gl.glow(true); gl.depth(true, false); System.arraycopy(pose, 0, cp, 0, 6); tape(cs, size, 1, 0, 0, o); if (o < .88f) { System.arraycopy(box, 0, cp, 0, 6); jacket(cs, 0, 1, 1, 0, 0); } boxSize = 1; gl.glow(false); gl.depth(true, true);
        }
        gl.cull(false);
    }
    private float boxSize = 1;
    private void wood(Shape s, float x, float y, float z, float w, float h, float d, float turn, float dim) { gl.set(uSheen, .5f, 40, .05f, 16); gl.set(uTexOn, 1); gl.bindTexture(woodTex); colour(0xFFFFFFFF, dim); M4.pose(m1, x, y, z, 0, 0, turn, w, h, d); put(s, m1, 0, 0); }
    private void deck(float up) {
        float dy = (up - 1) * 235; gl.set(uTexOn, 0); gl.set(uSheen, 0, 1, 0, 1); colour(0xFF17110D, .8f); M4.pose(m1, 0, y(252) + dy, -8, 0, 0, 0, 116, 78, 1); put(square, m1, 0, 0);
        gl.set(uSheen, .6f, 50, .10f, 9); gl.set(uTexOn, 1); gl.bindTexture(metalTex); colour(0xFFFFFFFF, 1); M4.pose(m1, 0, dy, 0, 0, 0, 0, 1, 1, 1); put(front2, m1, 0, 0);
        // bass on the left, treble on the right, each the average of half the light bars
        gl.set(uSheen, 0, 1, 0, 1); for (int i = 0; i < 2; i++) {
            float v = 0; for (int k = 0; k < 11; k++) v += shown[i * 11 + k] / 11; v = Math.min(1, v * 1.25f); float x = i == 0 ? -27 : 27, y = y(487) + dy, w = 50, h = 31; gl.set(uTexOn, 1); gl.bindTexture(meterTex); colour(0xFFFFFFFF, 1.06f); M4.pose(m1, x, y, 5.9f, 0, 0, 0, w, h, 1); put(square, m1, 0, 0);
            float t = mix(.80f, -.70f, v), py = y - h / 2 + 3.2f, len = 21.5f; gl.set(uTexOn, 0); colour(0xFFB3200F, 1); M4.pose(m1, x - (float) Math.sin(t) * len / 2, py + (float) Math.cos(t) * len / 2, 6.3f, 0, 0, t, .5f, len, 1); put(square, m1, 0, 0);
            colour(0xFF1A1512, 1); M4.pose(m1, x, py, 6.6f, 0, 0, 0, 3.4f, 3.4f, 1); put(disc, m1, 0, 0);
        }
    }
    private void shape(Shape s) { gl.bind(s.v, s.i); gl.layout(); gl.triangles(s.n); }
    /** m1 already holds the pose. `mirror` above 0 draws the reflection in the floor at that strength. */
    private void put(Shape s, float[] m, float mirror, float floor) {
        float[] q = m;
        if (mirror > 0) { System.arraycopy(m, 0, m3, 0, 16); for (int i = 0; i < 4; i++) m3[i * 4 + 1] = (i == 3 ? 2 * floor : 0) - m[i * 4 + 1]; q = m3; }
        M4.mul(mvp, vp, q); gl.matrix(uMvp, mvp); gl.matrix(uModel, m); shape(s);
    }
    private void colour(int c, float dim) { gl.set(uCol, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, dim); }
    private void start(float mirror, float floor) { gl.set(uFloor, floor, mirror > 0 ? 1 : 0, mirror * .42f, 0); gl.set(uSkin, 1, 0, 0, 0); gl.frontIsClockwise(mirror > 0); }
    private void jacket(Slot s, float lid, float dim, int pass, float mirror, float floor) {
        start(mirror, floor); M4.pose(m1, cp[0], cp[1], cp[2], cp[3], cp[4], cp[5], boxSize, boxSize, boxSize); M4.pose(m2, -35, 0, -8.5f, 0, lid, 0, 1, 1, 1); float[] m = lidM; M4.mul(m, m1, m2);
        if (pass == 1) { gl.set(uMode, 1); gl.set(uSheen, 2.0f, 7, 0, 0); put(baseGloss, m1, mirror, floor); put(lidGloss, m, mirror, floor); return; }
        gl.set(uMode, 0); gl.set(uSheen, .25f, 30, 0, 1); colour(0xFFFFFFFF, dim); gl.set(uTexOn, 0); put(back, m1, mirror, floor); put(inner, m, mirror, floor);
        if (look == DAYLIGHT && lid != 0) { colour(0xFFD9DEE2, dim); M4.pose(p1, 0, 0, -7.4f, 0, 0, 0, 67.6f, 106.8f, 1); M4.mul(p2, m1, p1); put(square, p2, mirror, floor); }
        colour(0xFF1B1730, dim); gl.set(uTexOn, s.in); if (s.front != 0) gl.bindTexture(s.front); put(front, m, mirror, floor); if (s.spine != 0) gl.bindTexture(s.spine); put(spineL, m, mirror, floor); put(spineR, m1, mirror, floor);
    }
    private final float[] lidM = new float[16], p1 = new float[16], p2 = new float[16];
    private void tape(Slot s, float size, int pass, float mirror, float floor, float o) {
        start(mirror, floor); M4.pose(m1, cp[0], cp[1], cp[2], cp[3], cp[4], cp[5], size, size, size); M4.pose(p1, 0, 0, 0, 0, PI, 0, 1, 1, 1); M4.mul(m2, m1, p1);
        if (pass == 1) { gl.set(uMode, 1); gl.set(uSheen, .5f, 16, 1, 0); put(glass, m1, mirror, floor); return; }
        boolean still = open > 0 || sel == want; int ta = label(s.a, still ? s : null, 0), tb = label(s.a, still ? s : null, 1), kind = Art.shell(s.a); boolean clear = kind >= Art.CLEAR; gl.set(uMode, 0); gl.set(uTexOn, 0); gl.set(uSheen, .1f, 40, .02f, 8);
        // the reels
        float p = wound, r1 = (float) Math.sqrt(mix(24.2f * 24.2f, 11.4f * 11.4f, p)), r2 = (float) Math.sqrt(mix(11.4f * 11.4f, 24.2f * 24.2f, p)), t = turn * 34; float[] r = {r1, r2};
        // the tape only runs one way, so on side B the reels turn the other way round, which looks the same from that side
        float way = (flipTo & 1) == 0 ? 1 : -1;
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? -21.25f : 21.25f, a = way * t / r[i] + (i == 0 ? .2f : .7f); gl.set(uTexOn, 1); gl.bindTexture(woundTex); colour(0xFFFFFFFF, 1); M4.pose(p1, x, 1.5f, 0, 0, 0, a, r[i], r[i], 1); M4.mul(p2, m1, p1); put(pack, p2, mirror, floor);
            gl.set(uTexOn, 0); M4.pose(p1, x, 1.5f, 0, 0, 0, a, 1, 1, 1); M4.mul(p2, m1, p1); put(core, p2, mirror, floor); put(hub, p2, mirror, floor); if (o > .95f) put(spindle, p2, mirror, floor);
            if (clear) {        // the tape runs from the reel round a roller in the corner
                float out = i == 0 ? -1 : 1, dx = out * 22.25f, dy = -28.5f, d = (float) Math.hypot(dx, dy), c = (r[i] - 3) / d, e = (float) Math.sqrt(1 - c * c); dx /= d; dy /= d; float nx = dx * c - out * dy * e, ny = dy * c + out * dx * e; strip(x + nx * r[i], 1.5f + ny * r[i], out * 43.5f + nx * 3, -27 + ny * 3, mirror, floor);
            }
        }
        if (clear) { put(guts, m1, mirror, floor); strip(-43.5f, -30, 43.5f, -30, mirror, floor); } else put(liner, m1, mirror, floor);
        put(fittings, m1, mirror, floor);
        // the shell: matte plastic, solid or see-through
        if (clear) gl.through(true); gl.set(uSkin, kind == Art.CLEAR ? .30f : kind == Art.SMOKE ? (look == DAYLIGHT ? .72f : .55f) : 1, kind == Art.WHITE ? .035f : .07f, 0, 0); colour(Art.SHELL[kind], 1); put(body, m1, mirror, floor); put(trap, m1, mirror, floor);
        // the print, or a home-made tape's paper label
        gl.through(true); gl.set(uSkin, 1, 0, 1, 0); gl.set(uTexOn, 1); Shape f = s.blank ? paper : face; if (ta != 0) { gl.bindTexture(ta); put(f, m1, mirror, floor); } if (tb != 0) { gl.bindTexture(tb); put(f, m2, mirror, floor); }
        gl.through(false); gl.set(uTexOn, 0); gl.set(uSkin, 1, 0, 0, 0);
    }
    private void strip(float x0, float y0, float x1, float y1, float mirror, float floor) { float dx = x1 - x0, dy = y1 - y0; M4.pose(p1, (x0 + x1) / 2, (y0 + y1) / 2, 0, 0, 0, (float) Math.atan2(dy, dx), (float) Math.hypot(dx, dy), .4f, 1); M4.mul(p2, m1, p1); put(strip, p2, mirror, floor); }
}
