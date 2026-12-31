public class PoseDump {
  public static void main(String[] a) {
    float[] ts = {0.28f, 0.61f, 0.90f, 1.40f, 1.87f};
    for (float t : ts) {
      float[] c = OniMaskPreview.center(t);
      float[] h = OniMaskPreview.hand(t, true);
      float[] aim = OniMaskPreview.aim(-5, 22, 0, h);
      float[] hp = OniMaskPreview.handPos(-5, 22, 0, aim[0], aim[1]);
      float[] lh = OniMaskPreview.hand(t, false);
      float[] la = OniMaskPreview.aim(5, 22, 0, lh);
      float[] lp = OniMaskPreview.handPos(5, 22, 0, la[0], la[1]);
      System.out.printf(java.util.Locale.US, "t=%.2f mask %.2f %.2f %.2f | rTarget %.2f %.2f %.2f rHand %.2f %.2f %.2f ang %.0f %.0f | lHand %.2f %.2f %.2f%n",
        t, c[0], c[1], c[2], h[0], h[1], h[2], hp[0], hp[1], hp[2], Math.toDegrees(aim[0]), Math.toDegrees(aim[1]), lp[0], lp[1], lp[2]);
    }
  }
}
