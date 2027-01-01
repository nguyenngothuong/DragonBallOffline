package mod;

import java.io.*;
import java.util.Random;
import javax.microedition.rms.RecordStore;
import x.*;

/**
 * Các map săn trùm: mỗi map một dãy boss ra lần lượt, hết dãy thì nghỉ 5 phút. Boss đi theo đường của Boss Baby (một ô
 * trong bảng boss của game, cờ xfxq + xe1a) và chỉ được ghi vào bảng khi người chơi đang đứng ở map săn trùm, nên người
 * không vào thì không có gì thay đổi. Móc thêm: {@link #owns}, {@link #cap} và {@link #fight} (xem patch_game.py).
 */
public final class SanTrum {
   private static final String[] GROUP = {"Naruto", "Thanh Gươm\nDiệt Quỷ"};
   /**
    * {id map, nhóm, x người vào, y người vào, x boss, y boss}; pixel, 24 một ô. Map chưa có trong bản build hoặc chưa có
    * điểm vào (0) thì không hiện trong menu.
    */
   private static final int[][] MAPS = {
      {189, 0, 576, 432, 936, 432},
      {188, 0, 672, 600, 1248, 600},
      {190, 1, 120, 408, 456, 408},
      {191, 1, 144, 384, 528, 384},
      {187, 1, 696, 696, 1008, 696},
   };
   private static final String[] MAP_NAME = {"Rừng\nTử Thần", "Thung Lũng\nTận Cùng", "Núi Tuyết", "Núi Nhện\nNatagumo", "Vô Hạn\nThành"};

   // ---------------------------------------------------------------- boss, theo map rồi theo thứ tự ra

   private static final String[][] NAME = {
      {"Akatsuki"},
      {"Sasuke", "Naruto"},
      {"Inosuke", "Zenitsu"},
      {"Nezuko", "Tanjiro"},
      {"Akaza"},
   };
   /**
    * Mỗi boss: {đầu, thân, chân, số đòn để hạ (máu = SĐ người chơi x số này), % máu tối đa người chơi mỗi đòn,
    * cải trang, vàng rơi}.
    */
   private static final int[][][] BOSS = {
      {{2512, 2513, 2514, 20, 3, 2039, 50000}},
      {{2503, 2504, 2505, 30, 4, 2027, 100000}, {2500, 2501, 2502, 45, 5, 2026, 200000}},
      {{1122, 1123, 1124, 20, 3, 1088, 50000}, {1125, 1126, 1127, 30, 3, 1090, 75000}},
      {{1128, 1129, 1130, 35, 4, 1091, 100000}, {1119, 1120, 1121, 45, 4, 1087, 150000}},
      {{2533, 2534, 2535, 60, 5, 2053, 250000}},
   };
   /**
    * Đòn đánh của từng boss: các khung thân lần lượt, ưu tiên khung mang chiêu riêng (Rasengan, Chidori, vuốt, sóng
    * tuyết); mỗi boss hai bộ dùng luân phiên.
    */
   private static final int[][][][] COMBO = {
      {{{9, 10, 13, 14, 14}, {11, 13, 9, 14, 14}}},
      {{{11, 9, 9, 13, 13, 14}, {21, 13, 13, 14, 14, 9}}, {{21, 9, 9, 11, 13, 14}, {11, 11, 13, 14, 14, 9}}},
      {{{13, 14, 10, 11}, {15, 13, 14, 14}}, {{15, 14, 10, 13}, {9, 13, 14, 14}}},
      {{{10, 11, 14, 13}, {9, 10, 13, 14}}, {{13, 14, 11, 10}, {21, 13, 14, 14}}},
      {{{19, 9, 10, 11, 13, 14, 16}, {16, 13, 14, 9, 11, 19}}},
   };
   /** Số nhịp game giữ mỗi khung. */
   private static final int HOLD = 4;
   /** Hiệu ứng phủ lúc chạm đòn cho boss không có khung chiêu riêng, 0 = không. */
   private static final int[][] AURA = {{0}, {0, 0}, {56, 57}, {2, 37}, {0}};
   /** Mỗi boss: {lời ra sân, lời khi đánh, lời khi đánh, lời khi gục}. */
   private static final String[][][] SAY = {
      {{"Mây đỏ đã tới.", "Ngươi không thoát được.", "Yếu quá!", "Tổ chức sẽ không quên..."}},
      {
         {"Ngươi chậm quá.", "Chidori!", "Đừng cản đường ta.", "Ta... thua rồi sao?"},
         {"Ta không bỏ cuộc đâu!", "Rasengan!", "Đỡ lấy này!", "Lần sau ta sẽ thắng!"},
      },
      {
         {"Heo rừng xông lên!", "Trư đột mãnh tiến!", "Đấu nữa đi!", "Ta chưa muốn thua..."},
         {"Sợ quá... nhưng phải đánh!", "Nhất thức!", "Nhanh như chớp!", "Cho ngủ một giấc..."},
      },
      {
         {"Ưm ưm!", "Ưm!", "Ưm ưm ưm!", "Ưm..."},
         {"Ta sẽ không lùi bước!", "Hơi thở của nước!", "Vũ điệu hỏa thần!", "Xin lỗi mọi người..."},
      },
      {{"Đấu hết sức đi!", "Mạnh lên nữa đi!", "Phá sát: La châm!", "Đòn hay lắm..."}},
   };
   /** Chiêu chưởng của từng boss: 1 Kamejoko, 3 Masenko, 5 Antomic. */
   private static final int[][] BEAM = {{5}, {3, 1}, {5, 3}, {5, 1}, {1}};
   /** Một đòn của người chơi trừ nhiều nhất chừng này % máu boss, để nhân vật mạnh cũng không hạ bằng một đòn. */
   private static final int CAP = 4;
   private static final int SMOKE = 22;
   private static final int FLASH = 21;
   private static final long HIT_MS = 1200L;
   /** Khoảng cách đứng đánh, đủ để thấy rõ cả hai. */
   private static final int REACH = 40;
   /** Khoảng cách đứng chưởng. */
   private static final int FAR = 120;
   /** Mỏm đá cao hơn người chơi tới chừng này thì boss nhảy lên đứng, cao hơn nữa thì đổi bên. */
   private static final int LEDGE = 96;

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
   private static final int[] step = new int[MAPS.length];
   private static final long[] restUntil = new long[MAPS.length];
   private static boolean loaded;

   private static xzs3 slot;
   /** Map đang có boss (chỉ số trong MAPS), -1 = không. */
   private static int active = -1;
   private static int here = -1;
   private static long readyAt;
   private static long tickAt;
   private static int lastX;
   private static int lastY;
   private static long nextHit;
   private static long landAt;
   private static long backAt;
   private static long giveUpAt;
   private static long sayAt;
   /** Đòn kế: chưởng hay đánh gần, đứng bên nào, cao hơn người chơi bao nhiêu. */
   private static boolean beam;
   private static int side = 1;
   private static int high;
   private static long moveAt;
   private static int hits;
   private static x430[] paints;
   private static int paintAt;

   private SanTrum() {
   }

   // ---------------------------------------------------------------- móc trong game

   /** Boss săn trùm dùng trần riêng thay cho trần 50.000 của boss tự tạo. */
   public static boolean owns(int tpl) {
      return tpl == TPL;
   }

   public static long cap(long damage) {
      return registered() ? Math.min(damage, Math.max(1L, slot.x3u4_J * (long)CAP / 100L)) : damage;
   }

   /**
    * Thay cách di chuyển và đánh của boss tự tạo cho riêng boss săn trùm: chạy vào đứng cách người chơi một quãng, ra
    * đòn gần hoặc lùi ra chưởng, thỉnh thoảng đổi bên. Không nổ "Bùm Bùm" như boss tự tạo khác. True = đã lo xong.
    */
   public static boolean fight(xyhq boss, xzs3 z, xyhq me) {
      if (z.x004_I != TPL) {
         return false;
      }
      if (active < 0 || boss == null || me == null || me.xyhq_J <= 0L) {
         return true;
      }
      long now = System.currentTimeMillis();
      if (landAt > 0L && now >= landAt) {
         landAt = 0L;
         effect(FLASH, (boss.xvkd_I + me.xvkd_I) / 2, me.xyhq_I - 14);
         int aura = AURA[active][step[active]];
         if (aura > 0) {
            effect(aura, boss.xvkd_I - boss.xv4z_I * -16, boss.xyhq_I);
         }
      }
      if (now < backAt) {
         return true;
      }
      int far = beam ? FAR : REACH;
      int x = me.xvkd_I + side * far;
      if (x < 36 || x > x2qg.xyhq_I - 36) {
         side = -side;
         x = me.xvkd_I + side * far;
      }
      int y = stand(x, me.xyhq_I);
      if (y < 0) {
         // Bên này là vách đá cao: thử bên kia, hai bên đều vướng thì đứng ngay chỗ người chơi
         side = -side;
         x = me.xvkd_I + side * far;
         y = stand(x, me.xyhq_I);
         if (y < 0) {
            x = me.xvkd_I;
            y = me.xyhq_I;
         }
      }
      y -= high;
      boolean there = Math.abs(boss.xvkd_I - x) <= 6 && Math.abs(boss.xyhq_I - y) <= 20;
      if (!there && now < giveUpAt) {
         if (now >= moveAt && now >= nextHit - 400L) {
            moveAt = now + 120L;
            xm4j.xyhq_V(boss, x, y);
         }
         return true;
      }
      if (now < nextHit) {
         return true;
      }
      boss.xv4z_I = (byte)(boss.xvkd_I > me.xvkd_I ? -1 : 1);
      attack(boss, z, me);
      if (now >= sayAt) {
         sayAt = now + 6000L + (long)RNG.nextInt(3000);
         boss.x3u4_V(SAY[active][step[active]][1 + RNG.nextInt(2)]);
      }
      nextHit = now + (beam ? HIT_MS + 500L : HIT_MS);
      landAt = now + 350L;
      plan();
      giveUpAt = nextHit + 1200L;
      return true;
   }

   /**
    * Độ cao boss đứng được ở cột x, gần độ cao y nhất có thể: dưới chân còn mặt đất thì giữ y, đang nằm trong lòng đất
    * thì lên mặt đất phía trên. -1 = ngoài map hoặc vách cao quá.
    */
   private static int stand(int x, int y) {
      if (x < 36 || x > x2qg.xyhq_I - 36) {
         return -1;
      }
      int row = (y + 23) / 24;
      for (int r = row; r < x2qg.xvkd_I; r++) {
         if (x2qg.x3u4_Z(x, r * 24, 2)) {
            return y;
         }
      }
      for (int r = row - 1; r >= 0 && y - r * 24 <= LEDGE; r--) {
         if (x2qg.x3u4_Z(x, r * 24, 2)) {
            return r * 24;
         }
      }
      return -1;
   }

   /** Cứ bốn đòn: hai đòn gần, một đòn sau khi vòng sang bên kia, một đòn lùi ra chưởng (nửa số lần bay cao). */
   private static void plan() {
      int r = ++hits % 4;
      beam = r == 3;
      high = beam && RNG.nextInt(2) == 0 ? 56 : 0;
      if (r == 1 || beam && RNG.nextInt(2) == 0) {
         side = -side;
      }
   }

   private static void attack(xyhq boss, xzs3 z, xyhq me) {
      int[][] set = COMBO[active][step[active]];
      // {chiêu, cấp, hồi chiêu, % sát thương}. Chưởng dùng hình của game; đòn gần dùng cấp 0 (không có trong bảng
      // chiêu) nên game lấy luôn số chiêu làm mã hình chiêu
      int[] row = z.x3u4_aaI[0];
      if (beam) {
         row[0] = BEAM[active][step[active] % BEAM[active].length];
         row[1] = 7;
      } else {
         row[0] = paint(set[hits % set.length]);
         row[1] = 0;
      }
      xm4j.xyhq_V(boss, z, me, row);
   }

   /** Thêm một hình chiêu gồm đúng các khung này vào cuối bảng hình chiêu của game, dùng lại mỗi đòn. */
   private static int paint(int[] frames) {
      x430[] all = x1at.x3u4_ax430;
      if (all != paints) {
         x430[] more = new x430[all.length + 1];
         System.arraycopy(all, 0, more, 0, all.length);
         paintAt = all.length;
         more[paintAt] = new x430();
         x1at.x3u4_ax430 = paints = more;
      }
      x430 p = paints[paintAt];
      p.x3u4_I = paintAt;
      p.xvkd_I = 80;
      xwro[] seq = new xwro[frames.length * HOLD];
      for (int i = 0; i < seq.length; i++) {
         seq[i] = new xwro();
         seq[i].x3u4_I = frames[i / HOLD];
      }
      p.x3u4_axwro = seq;
      p.xvkd_axwro = seq;
      return paintAt;
   }

   // ---------------------------------------------------------------- menu

   private static boolean lan() {
      return x391.x9xs_Z();
   }

   private static String clock(long ms) {
      long s = (ms + 999L) / 1000L;
      return s / 60L + ":" + (s % 60L < 10L ? "0" : "") + s % 60L;
   }

   private static boolean offered(int m) {
      String[] info = xk3w.x3u4_aString(MAPS[m][0]);
      return MAPS[m][2] > 0 && info != null && info.length >= 2;
   }

   /** Bước một: chọn nhóm. */
   static void menu() {
      xfi1 v = new xfi1("");
      for (int g = 0; g < GROUP.length; g++) {
         for (int m = 0; m < MAPS.length; m++) {
            if (MAPS[m][1] == g && offered(m)) {
               v.x3u4_V(AutoMenu.item(GROUP[g], AutoMenu.HUNT_GROUP, new Integer(g)));
               break;
            }
         }
      }
      AutoMenu.show(v);
   }

   /** Bước hai: chọn map, kèm boss đang chờ hoặc giờ nghỉ còn lại. */
   static void menu(int g) {
      load();
      xfi1 v = new xfi1("");
      long now = System.currentTimeMillis();
      for (int m = 0; m < MAPS.length; m++) {
         if (MAPS[m][1] == g && offered(m)) {
            String s = restUntil[m] > now ? "Nghỉ " + clock(restUntil[m] - now) : NAME[m][step[m]];
            v.x3u4_V(AutoMenu.item(MAP_NAME[m] + "\n" + s, AutoMenu.HUNT_MAP, new Integer(m)));
         }
      }
      AutoMenu.show(v);
   }

   static void go(int m) {
      if (lan()) {
         AutoMod.say("Săn trùm chỉ chơi một mình, không chơi LAN");
         return;
      }
      if (!x6uu.x3u4_Z(MAPS[m][0], MAPS[m][2], MAPS[m][3])) {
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
         for (int n = in.readByte(); n > 0; n--) {
            int m = find(in.readShort());
            int k = in.readByte();
            long rest = in.readLong();
            if (m >= 0) {
               step[m] = k >= 0 && k < BOSS[m].length ? k : 0;
               restUntil[m] = Math.min(rest, System.currentTimeMillis() + REST_MS);
            }
         }
      } catch (Exception e) {
      }
   }

   private static void save() {
      try {
         ByteArrayOutputStream o = new ByteArrayOutputStream();
         DataOutputStream out = new DataOutputStream(o);
         out.writeByte(MAPS.length);
         for (int m = 0; m < MAPS.length; m++) {
            out.writeShort(MAPS[m][0]);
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
         // Boss hay vòng ra sau lưng làm mất mục tiêu: chưa ngắm ai thì ngắm boss, đang ngắm thứ khác thì để yên
         xyhq t = me.x3u4_xyhq;
         boolean stale = t != null && t != c && t.x652_I == c.x652_I; // con ở map trước hoặc con vừa gục
         if (stale || t == null && me.x3u4_x9io == null && me.x3u4_xkb0 == null && me.x3u4_xjn4 == null) {
            AutoHunt.aim(me, c);
            xyhq.x4j7_Z = true; // như tự bấm vào boss: nhảy ra ngoài tầm đánh vẫn giữ ngắm
         }
      }
   }

   private static void effect(int id, int x, int y) {
      xss0.x3u4_V(new xrzw(id, x, y, 2, 1, -1));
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
      slot.x102_I = MAPS[m][4];
      slot.xfxq_Z = true;
      slot.xe1a_Z = true;
      slot.x8mt_J = Long.MAX_VALUE;
      slot.x37m_J = 0L;
      // Đòn dày hơn 1,6 giây một lần nên mỗi đòn chỉ trừ 75% số ở bảng boss
      slot.x3u4_aaI = new int[][]{{0, 0, (int)HIT_MS, 75}};
      slot.x3u4_aJ = new long[1];
      // Cho thấy boss ra sân và nói xong rồi mới lao vào
      backAt = nextHit = System.currentTimeMillis() + 900L;
      giveUpAt = nextHit + 3000L;
      sayAt = nextHit + 4000L;
      landAt = 0L;
      beam = false;
      high = 0;
      lastX = MAPS[m][4];
      lastY = MAPS[m][5];
      xm4j.xa7i_V(slot);
      place(m);
      active = m;
      effect(SMOKE, lastX, lastY);
      xyhq c = live();
      if (c != null) {
         c.x3u4_V(SAY[m][step[m]][0]);
      }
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
         }
         xyhq me = xyhq.x3u4_xyhq();
         if (me != null && me.x3u4_xyhq != null && me.x3u4_xyhq.x652_I == -20000 - slot.x3u4_I) {
            me.x3u4_xyhq = null;
            xyhq.x4j7_Z = false;
         }
      }
      off();
   }

   private static void killed(int m, long now) {
      int k = step[m];
      boolean last = k == BOSS[m].length - 1;
      int[] b = BOSS[m][k];
      remove();
      effect(FLASH, lastX, lastY);
      effect(SMOKE, lastX, lastY);
      drop(b, last, lastX, lastY);
      AutoMod.say(NAME[m][k] + ": " + SAY[m][k][3]);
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
      x4jp.x3u4_I(GOLD, b[6], x - 20, y);
      if (RNG.nextInt(100) < (last ? DROP_LAST : DROP)) {
         int[] id = {50, 77, 103, 94, 5};
         int[] v = {20 + RNG.nextInt(11), 20 + RNG.nextInt(11), 20 + RNG.nextInt(11), 10 + RNG.nextInt(11), 10 + RNG.nextInt(11)};
         x4jp.x3u4_I(b[5], 1, id, v, x + 20, y);
      }
   }
}
