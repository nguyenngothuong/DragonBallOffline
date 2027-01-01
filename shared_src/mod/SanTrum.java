package mod;

import java.io.*;
import java.util.Random;
import javax.microedition.rms.RecordStore;
import x.*;

/**
 * Hai map săn trùm: mỗi map một dãy boss ra lần lượt, hết dãy thì nghỉ 5 phút. Boss đi theo đường của Boss Baby (một ô
 * trong bảng boss của game, cờ xfxq + xe1a) và chỉ được ghi vào bảng khi người chơi đang đứng ở map săn trùm, nên người
 * không vào thì không có gì thay đổi. Móc thêm: {@link #uncapped} và {@link #quiet} (xem patch_game.py).
 */
public final class SanTrum {
   /** {id map, x người vào, y người vào, x boss, y boss}; pixel, 24 một ô. */
   private static final int[][] MAPS = {
      {188, 672, 600, 1248, 600},
      {187, 696, 696, 1008, 696},
   };
   private static final String[] MAP_NAME = {"Thung Lũng\nTận Cùng", "Vô Hạn\nThành"};

   private static final String[][] NAME = {
      {"Akatsuki", "Sasuke", "Naruto"},
      {"Inosuke", "Zenitsu", "Nezuko", "Tanjiro", "Akaza"},
   };
   /**
    * Mỗi boss: {đầu, thân, chân, số đòn để hạ (máu = SĐ người chơi x số này), % máu tối đa người chơi mỗi đòn,
    * chiêu, cải trang, vàng rơi}.
    */
   private static final int[][][] BOSS = {
      {
         {2512, 2513, 2514, 20, 3, 5, 2039, 50000},
         {2503, 2504, 2505, 35, 5, 3, 2027, 100000},
         {2500, 2501, 2502, 60, 7, 1, 2026, 200000},
      },
      {
         {1122, 1123, 1124, 20, 3, 4, 1088, 50000},
         {1125, 1126, 1127, 30, 4, 9, 1090, 75000},
         {1128, 1129, 1130, 40, 5, 2, 1091, 100000},
         {1119, 1120, 1121, 55, 6, 1, 1087, 150000},
         {2533, 2534, 2535, 90, 8, 17, 2053, 250000},
      },
   };

   /** Mã mẫu của ô boss, không trùng boss nào của game. */
   private static final int TPL = -950;
   private static final long NEXT_MS = 5000L;
   private static final long REST_MS = 300000L;
   /** % rơi cải trang: boss thường, boss cuối dãy. */
   private static final int DROP = 10;
   private static final int DROP_LAST = 20;
   private static final int GOLD = 190;
   private static final String STORE = "santrum";

   private static final Random RNG = new Random();
   private static final int[] step = new int[2];
   private static final long[] restUntil = new long[2];
   private static boolean loaded;

   private static xzs3 slot;
   /** Map đang có boss (chỉ số trong MAPS), -1 = không. */
   private static int active = -1;
   private static int here = -1;
   private static long readyAt;
   private static long tickAt;
   private static int lastX;
   private static int lastY;

   private SanTrum() {
   }

   // ---------------------------------------------------------------- móc trong game

   /** Boss săn trùm nhận đủ sát thương, không bị trần 50.000 một đòn của boss tự tạo. */
   public static boolean uncapped(int tpl) {
      return tpl == TPL;
   }

   /** Không nổ "Bùm Bùm" trừ 10% máu mỗi vài giây: sức boss chỉ theo bảng ở trên. */
   public static boolean quiet(int tpl) {
      return tpl == TPL;
   }

   // ---------------------------------------------------------------- menu

   private static boolean lan() {
      return x391.x9xs_Z();
   }

   private static String clock(long ms) {
      long s = (ms + 999L) / 1000L;
      return s / 60L + ":" + (s % 60L < 10L ? "0" : "") + s % 60L;
   }

   static void menu() {
      load();
      xfi1 v = new xfi1("");
      long now = System.currentTimeMillis();
      for (int m = 0; m < MAPS.length; m++) {
         String s = restUntil[m] > now ? "Nghỉ " + clock(restUntil[m] - now) : NAME[m][step[m]];
         v.x3u4_V(AutoMenu.item(MAP_NAME[m] + "\n" + s, AutoMenu.HUNT_MAP, new Integer(m)));
      }
      AutoMenu.show(v);
   }

   static void go(int m) {
      if (lan()) {
         AutoMod.say("Săn trùm chỉ chơi một mình, không chơi LAN");
         return;
      }
      if (!x6uu.x3u4_Z(MAPS[m][0], MAPS[m][1], MAPS[m][2])) {
         AutoMod.say("Chưa đến được map này");
      }
   }

   /** Đồng hồ nghỉ, chỉ vẽ khi đang đứng ở map săn trùm. */
   static void paint(xrin g) {
      int m = find(x2qg.xz82_I);
      long now = System.currentTimeMillis();
      if (m >= 0 && restUntil[m] > now) {
         xfp4.xjjj_xfp4.x3u4_V(g, "Boss ra lại sau " + clock(restUntil[m] - now), xjcx.x652_I / 2, 60, 2, xfp4.x5p9_xfp4);
      }
   }

   // ---------------------------------------------------------------- lưu tiến độ

   private static void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      try {
         RecordStore s = RecordStore.openRecordStore(STORE, true);
         byte[] b = s.getNumRecords() > 0 ? s.getRecord(1) : null;
         s.closeRecordStore();
         if (b == null) {
            return;
         }
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
         for (int m = 0; m < MAPS.length; m++) {
            int k = in.readByte();
            step[m] = k >= 0 && k < BOSS[m].length ? k : 0;
            restUntil[m] = Math.min(in.readLong(), System.currentTimeMillis() + REST_MS);
         }
      } catch (Exception e) {
      }
   }

   private static void save() {
      try {
         ByteArrayOutputStream o = new ByteArrayOutputStream();
         DataOutputStream out = new DataOutputStream(o);
         for (int m = 0; m < MAPS.length; m++) {
            out.writeByte(step[m]);
            out.writeLong(restUntil[m]);
         }
         byte[] b = o.toByteArray();
         RecordStore s = RecordStore.openRecordStore(STORE, true);
         if (s.getNumRecords() > 0) {
            s.setRecord(1, b, 0, b.length);
         } else {
            s.addRecord(b, 0, b.length);
         }
         s.closeRecordStore();
      } catch (Exception e) {
      }
   }

   // ---------------------------------------------------------------- mỗi nhịp

   private static int find(int map) {
      for (int m = 0; m < MAPS.length; m++) {
         if (MAPS[m][0] == map) {
            return m;
         }
      }
      return -1;
   }

   static void tick() {
      long now = System.currentTimeMillis();
      if (now - tickAt < 200L) {
         return;
      }
      tickAt = now;
      int m = find(x2qg.xz82_I);
      if (m != here) {
         // Rời map: cất boss đang ra, lần sau vào lại là đúng con đó, đầy máu
         remove();
         here = m;
         readyAt = now + 1500L;
      }
      xyhq me = xyhq.x3u4_xyhq();
      if (m < 0 || me == null || lan()) {
         return;
      }
      load();
      // Vào game lại thì bảng boss được dựng mới, ô cũ không còn
      if (active >= 0 && !registered()) {
         active = -1;
         slot = null;
      }
      if (active < 0) {
         if (now >= readyAt && restUntil[m] <= now && me.xyhq_J > 0L) {
            spawn(m, me);
         }
         return;
      }
      if (slot.x8mt_J <= 0L) {
         // Game đã tự dọn boss vì hết máu
         killed(m, now);
         return;
      }
      xyhq c = live();
      if (c == null) {
         xm4j.xa7i_V(slot);
         place(m);
      } else {
         lastX = c.xvkd_I;
         lastY = c.xyhq_I;
      }
   }

   private static boolean registered() {
      return slot != null && slot.x3u4_I >= 0 && slot.x3u4_I < xm4j.x7p7_I && xm4j.x3u4_axzs3[slot.x3u4_I] == slot;
   }

   /** Ô boss dùng chung cho cả hai map (người chơi chỉ đứng ở một map). */
   private static boolean register() {
      xm4j.xt2k_V();
      if (registered()) {
         return true;
      }
      int n = xm4j.x7p7_I;
      for (int i = 0; i < n; i++) {
         if (xm4j.x3u4_axzs3[i] != null && xm4j.x3u4_axzs3[i].x004_I == TPL) {
            slot = xm4j.x3u4_axzs3[i];
            return true;
         }
      }
      if (n >= xm4j.x3u4_axzs3.length) {
         return false;
      }
      slot = new xzs3(-1, -1, TPL, 0, -1, 2, "Boss", 0, 0, 0, 1L, 1, 0);
      slot.x3u4_I = n;
      xm4j.x3u4_axzs3[n] = slot;
      xm4j.x7p7_I = n + 1;
      return true;
   }

   private static xyhq live() {
      int id = -20000 - slot.x3u4_I;
      for (int i = 0; i < x1at.x004_xfi1.size(); i++) {
         xyhq c = (xyhq)x1at.x004_xfi1.elementAt(i);
         if (c != null && c.x652_I == id) {
            return c;
         }
      }
      return null;
   }

   private static void spawn(int m, xyhq me) {
      if (!register()) {
         return;
      }
      int[] b = BOSS[m][step[m]];
      long hp = Math.max(10L, me.xz82_J) * (long)b[3];
      long dmg = me.x004_J / 100L * (long)b[4] + me.x004_J % 100L * (long)b[4] / 100L;
      slot.x3u4_String = NAME[m][step[m]];
      slot.x1oh_I = b[0];
      slot.xv4z_I = b[1];
      slot.x652_I = b[2];
      slot.x3u4_J = hp;
      slot.xf2c_J = hp;
      slot.xaqf_I = (int)Math.max(1L, Math.min(2000000000L, dmg));
      slot.xz82_I = MAPS[m][0];
      slot.x102_I = MAPS[m][3];
      slot.xfxq_Z = true;
      slot.xe1a_Z = true;
      slot.x8mt_J = Long.MAX_VALUE;
      slot.x37m_J = 0L;
      // {chiêu, cấp, hồi chiêu (ms), % sát thương}
      slot.x3u4_aaI = new int[][]{{b[5], 7, 1500, 100}};
      slot.x3u4_aJ = new long[1];
      lastX = MAPS[m][3];
      lastY = MAPS[m][4];
      xm4j.xa7i_V(slot);
      place(m);
      active = m;
      x7z2.x3u4_V("BOSS " + slot.x3u4_String + " vừa xuất hiện tại " + AutoPaint.mapName(MAPS[m][0]));
   }

   private static void place(int m) {
      xyhq c = live();
      if (c != null) {
         c.xvkd_I = lastX;
         c.xyhq_I = lastY;
      }
   }

   private static void off() {
      if (registered()) {
         slot.xz82_I = -1;
         slot.x8mt_J = 0L;
         slot.xf2c_J = slot.x3u4_J;
      }
      active = -1;
   }

   private static void remove() {
      if (active < 0) {
         return;
      }
      if (registered()) {
         xyhq c = live();
         if (c != null) {
            x1at.x004_xfi1.x3u4_Z(c);
            xyhq me = xyhq.x3u4_xyhq();
            if (me != null && me.x3u4_xyhq == c) {
               me.x3u4_xyhq = null;
            }
         }
      }
      off();
   }

   private static void killed(int m, long now) {
      int k = step[m];
      boolean last = k == BOSS[m].length - 1;
      int[] b = BOSS[m][k];
      remove();
      drop(b, last, lastX, lastY);
      step[m] = last ? 0 : k + 1;
      if (last) {
         restUntil[m] = now + REST_MS;
         AutoMod.say("Đã hạ hết boss, 5 phút nữa ra lại");
      }
      readyAt = now + NEXT_MS;
      save();
   }

   /** Đồ không ghi chủ nên bot không nhặt được. Cải trang vĩnh viễn (không có dòng hạn sử dụng). */
   private static void drop(int[] b, boolean last, int x, int y) {
      x4jp.x3u4_I(GOLD, b[7], x - 20, y);
      if (RNG.nextInt(100) < (last ? DROP_LAST : DROP)) {
         int[] id = {50, 77, 103, 94, 5};
         int[] v = {20 + RNG.nextInt(11), 20 + RNG.nextInt(11), 20 + RNG.nextInt(11), 10 + RNG.nextInt(11), 10 + RNG.nextInt(11)};
         x4jp.x3u4_I(b[6], 1, id, v, x + 20, y);
      }
   }
}
