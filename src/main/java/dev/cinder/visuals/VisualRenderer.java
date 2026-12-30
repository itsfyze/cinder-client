package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.Vec3;
/** Cinder implements this on Minecraft 1.21.11. No GUI/render backend is supplied in this kit. */
public interface VisualRenderer {
 default void beginModule(String id) {}
 void particle(Vec3 position,Vec3 velocity,int argb,float size,int lifeMs);
 void ring(Vec3 position,float radius,float thickness,int argb,float alpha);
 void line(Vec3 a,Vec3 b,float width,int argb,float alpha);
 default void lineDepth(Vec3 a,Vec3 b,float width,int argb,float alpha,boolean throughWalls) { line(a,b,width,argb,alpha); }
 default void boxSides(Vec3 a,Vec3 b,int argb,float alpha,boolean throughWalls) {}
 default void spawnerBeam(double x, double z, double bottom, double top, double radius, int argb, float alpha, double pulse, boolean throughWalls) {}
 default void radialDisc(Vec3 center, double radius, int segments, int argb, float alpha, boolean throughWalls) {}
 default boolean inView(Vec3 lower, Vec3 upper) { return true; }
 default void modelQuad(Vec3[] corners,int color,float alpha,boolean throughWalls) {}
 /** Each color covers four triples of chunk-local X/Z and absolute Y. */
 default int blockQuads(int originX, int originZ, short[] positions, int[] colors, float alpha, boolean throughWalls) {
     Vec3[] corners = new Vec3[4];
     int submitted = 0;
     for (int i = 0; i < colors.length; i++) {
         if (Math.round((colors[i] >>> 24) * Math.clamp(alpha, 0f, 1f)) == 0) continue;
         for (int v = 0; v < 4; v++) {
             int offset = i * 12 + v * 3;
             corners[v] = new Vec3(originX + positions[offset], positions[offset + 1], originZ + positions[offset + 2]);
         }
         modelQuad(corners, colors[i], alpha, throughWalls);
         submitted++;
     }
     return submitted;
 }
 default void petal(Vec3 center,float size,float spin,int color,float alpha,float glow) {}
 void label(Vec3 position,String text,float scale,int argb,boolean background);
}


