package src.test;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class MazeSample6 extends JFrame
{
	public MazeSample6()
	{
		setTitle("CURSED CASTLE - 1F: 城門・エントランス");
		setDefaultCloseOperation(EXIT_ON_CLOSE);

		MyJPanel myJPanel = new MyJPanel();
		Container c = getContentPane();
		c.add(myJPanel);
		pack();                          // パネルの大きさに合わせる
		setLocationRelativeTo(null);
		setVisible(true);
		myJPanel.requestFocusInWindow(); // 起動直後からキーを受け付ける
	}

	/***************** main ****************************/
	public static void main(String[] args)
	{
		SwingUtilities.invokeLater(() -> new MazeSample6());
	}

	/********************************************************
		MyJPanel:パネル
	*********************************************************/
	public class MyJPanel extends JPanel implements KeyListener, ActionListener
	{
		int rows = 21, cols = 21;        // 必ず奇数
		int[][] maze;
		final int SIZE = 32;             // 1マスの大きさ(px) ※少し見やすく拡大
		final int TIME_AREA_HEIGHT = 42; // 下部タイマー欄の高さ(px)
		int px = 1, py = 1;              // プレイヤーの位置(列, 行)
		boolean facingLeft = false;      // ★ キャラの左右向き
		int stepCount = 0;               // ★ 歩行モーション用カウンタ
		boolean clear = false;

		int floor = 0;                   // 現在の階層（newMazeで1になる）
		int selectedChara = 1;           // 選んだキャラ番号（1〜4）
		boolean isSelecting = true;      // 起動時はキャラ選択画面からスタート

		// 4種類の画像ファイル名とキャラ名
		final String[] IMAGE_FILES = {"mahotsukai_01.png", "oji.png", "yumitsukai.png", "daitenshi.png"};
		final String[] CHARA_NAMES = {"魔法使い", "王子", "弓使い", "大天使"};
		Image[] charaImages = new Image[4];

		// ★ 1階（城門・エントランス）の装飾用データ
		List<Point> torches = new ArrayList<>(); // 壁に飾る松明の位置

		javax.swing.Timer timer;
		long startTime;                  // 計測開始時刻(ミリ秒)
		double clearTime = 0.0;          // クリア時の経過秒数

		// ★ お城・エントランス用カラーパレット
		final Color STONE_DARK   = new Color(34, 36, 44);     // 城壁のベース色
		final Color STONE_LIGHT  = new Color(58, 62, 74);     // 石レンガの表面
		final Color STONE_EDGE   = new Color(82, 87, 102);    // ハイライト
		final Color FLOOR_BASE   = new Color(76, 74, 82);     // 石畳の床
		final Color FLOOR_LINE   = new Color(54, 52, 60);     // 石畳の目地
		final Color CARPET_RED   = new Color(155, 28, 42);    // エントランスの赤絨毯
		final Color CARPET_GOLD  = new Color(218, 175, 65);   // 絨毯の金縁

		public MyJPanel()
		{
			setPreferredSize(new Dimension(cols * SIZE, rows * SIZE + TIME_AREA_HEIGHT));
			setFocusable(true);
			addKeyListener(this);

			loadImages();
			timer = new javax.swing.Timer(80, this); // 炎のゆらめき用に少し滑らかに更新
		}

		// 画像ファイルを読み込むメソッド
		void loadImages()
		{
			for (int i = 0; i < IMAGE_FILES.length; i++)
			{
				String path = "images/" + IMAGE_FILES[i];
				File file = new File(path);
				if (file.exists())
				{
					charaImages[i] = new ImageIcon(path).getImage();
				}
			}
		}

		// 新しい迷路を作ってスタートに戻し、タイマーもリセットする
		void newMaze()
		{
			floor++;
			maze = MazeGenerator.generate(rows, cols);
			maze[rows - 2][cols - 2] = 2;    // ゴール（2階への大階段）
			px = 1;
			py = 1;
			facingLeft = false;
			stepCount = 0;
			clear = false;
			clearTime = 0.0;

			// ★ 壁のいくつかに松明（トーチ）を配置してエントランスの雰囲気を出す
			torches.clear();
			Random rand = new Random();
			for (int r = 1; r < rows - 1; r += 2) {
				for (int c = 2; c < cols - 2; c += 3) {
					// 上が壁で下が通路になっている場所に松明を掛ける
					if (maze[r][c] == 1 && maze[r + 1][c] == 0 && rand.nextInt(3) == 0) {
						torches.add(new Point(c, r));
					}
				}
			}

			startTime = System.currentTimeMillis();
			timer.start();
		}

		@Override
		public void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			Graphics2D g2 = (Graphics2D) g;
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			// キャラクター選択画面の描画
			if (isSelecting)
			{
				drawSelectScreen(g2);
				return;
			}

			long now = System.currentTimeMillis();

			// 1. 迷路（お城の石畳・石レンガ壁・赤絨毯・大階段）の描画
			for (int row = 0; row < rows; row++)
			{
				for (int col = 0; col < cols; col++)
				{
					int x = col * SIZE;
					int y = row * SIZE;

					if (maze[row][col] == 1)
					{
						drawCastleWall(g2, x, y, SIZE, row, col);
					}
					else
					{
						drawCastleFloor(g2, x, y, SIZE, row, col);

						// ゴール（次の階へ登る大階段）
						if (maze[row][col] == 2)
						{
							drawStairsGoal(g2, x, y, SIZE, now);
						}
					}
				}
			}

			// 2. スタート地点の「城門（鉄格子アーチ）」を描画
			drawCastleGate(g2, 1 * SIZE, 1 * SIZE, SIZE);

			// 3. 壁の松明（トーチ）と暖かい光のゆらめき
			for (int i = 0; i < torches.size(); i++)
			{
				Point t = torches.get(i);
				drawTorch(g2, t.x * SIZE, t.y * SIZE, SIZE, now + i * 300);
			}

			// 4. プレイヤー描画（左右反転＋歩行上下モーション＋足元の影）
			int bobY = (stepCount % 2 == 1) ? -2 : 0;
			g2.setColor(new Color(0, 0, 0, 90));
			g2.fillOval(px * SIZE + 6, py * SIZE + SIZE - 8, SIZE - 12, 6); // 足元の影
			drawChara(g2, selectedChara, px * SIZE + 2, py * SIZE + 2 + bobY, SIZE - 4, facingLeft);

			// 5. お城の雰囲気を引き締める周辺減光（四隅を少し暗くするビネット効果）
			int mapW = cols * SIZE;
			int mapH = rows * SIZE;
			RadialGradientPaint vignette = new RadialGradientPaint(
				new Point2D.Float(mapW / 2f, mapH / 2f),
				mapW * 0.72f,
				new float[]{0.55f, 1.0f},
				new Color[]{new Color(0, 0, 0, 0), new Color(10, 8, 18, 145)}
			);
			g2.setPaint(vignette);
			g2.fillRect(0, 0, mapW, mapH);

			// 6. 下部ステータス欄（中世の石版・金枠風HUD）
			drawCastleHUD(g2, mapW, mapH, now);

			// 7. クリア表示
			if (clear)
			{
				g2.setColor(new Color(15, 12, 24, 190));
				g2.fillRect(0, mapH / 2 - 55, mapW, 110);
				g2.setColor(CARPET_GOLD);
				g2.drawLine(0, mapH / 2 - 55, mapW, mapH / 2 - 55);
				g2.drawLine(0, mapH / 2 + 55, mapW, mapH / 2 + 55);

				g2.setFont(new Font("Serif", Font.BOLD, 34));
				g2.drawString("ENTRANCE CLEARED!", 145, mapH / 2 - 10);
				g2.setColor(Color.WHITE);
				g2.setFont(new Font("SansSerif", Font.PLAIN, 17));
				g2.drawString("Press [R] to Climb Upper Floor", 195, mapH / 2 + 28);
			}
		}

		// ★ 重厚な石レンガ壁の描画
		void drawCastleWall(Graphics2D g2, int x, int y, int s, int row, int col)
		{
			g2.setColor(STONE_DARK);
			g2.fillRect(x, y, s, s);

			// 2段の石レンガブロックを描画
			int half = s / 2;
			g2.setColor(STONE_LIGHT);
			if (row % 2 == 0) {
				g2.fillRect(x + 1, y + 1, s - 2, half - 2);
				g2.fillRect(x + 1, y + half + 1, half - 2, half - 2);
				g2.fillRect(x + half + 1, y + half + 1, half - 2, half - 2);
			} else {
				g2.fillRect(x + 1, y + 1, half - 2, half - 2);
				g2.fillRect(x + half + 1, y + 1, half - 2, half - 2);
				g2.fillRect(x + 1, y + half + 1, s - 2, half - 2);
			}

			// 上端に薄いハイライト（立体感）
			g2.setColor(STONE_EDGE);
			g2.drawLine(x + 1, y + 1, x + s - 2, y + 1);
		}

		// ★ 石畳の床＆エントランス絨毯の描画
		void drawCastleFloor(Graphics2D g2, int x, int y, int s, int row, int col)
		{
			g2.setColor(FLOOR_BASE);
			g2.fillRect(x, y, s, s);

			// 石畳の十字目地と微妙な色ムラ
			g2.setColor(FLOOR_LINE);
			g2.drawRect(x, y, s, s);
			g2.drawLine(x + s / 2, y, x + s / 2, y + s);
			g2.drawLine(x, y + s / 2, x + s, y + s / 2);

			// 1行目（スタートから続くメイン通路）に王宮のレッドカーペットを敷く
			if (row == 1 && col >= 1 && col <= 7) {
				g2.setColor(CARPET_RED);
				g2.fillRect(x, y + 4, s, s - 8);
				g2.setColor(CARPET_GOLD);
				g2.drawLine(x, y + 5, x + s, y + 5);
				g2.drawLine(x, y + s - 6, x + s, y + s - 6);
			}
		}

		// ★ スタート地点の城門（エントランスゲート）
		void drawCastleGate(Graphics2D g2, int x, int y, int s)
		{
			// 左側の壁から入った城門のアーチ枠
			g2.setColor(new Color(45, 30, 20));
			g2.fillRect(x - 2, y + 2, 6, s - 4);
			g2.setColor(CARPET_GOLD);
			g2.drawRect(x - 2, y + 2, 6, s - 4);
		}

		// ★ 壁の松明（トーチ）とゆらめく炎
		void drawTorch(Graphics2D g2, int x, int y, int s, long time)
		{
			int cx = x + s / 2;
			int cy = y + s / 2 + 2;

			// 暖かい光の広がり（放射グラデーション）
			float flicker = (float) (0.9 + 0.1 * Math.sin(time * 0.02));
			RadialGradientPaint light = new RadialGradientPaint(
				new Point2D.Float(cx, cy + 8),
				s * 1.4f * flicker,
				new float[]{0.0f, 1.0f},
				new Color[]{new Color(255, 170, 50, 95), new Color(255, 140, 30, 0)}
			);
			g2.setPaint(light);
			g2.fillOval(cx - (int)(s * 1.4), cy - (int)(s * 1.4) + 8, (int)(s * 2.8), (int)(s * 2.8));

			// 燭台（鉄のホルダー）
			g2.setColor(new Color(30, 30, 35));
			g2.fillRect(cx - 2, cy, 4, 9);

			// 炎（オレンジ＋黄色の芯）
			int flameH = 7 + (int) (Math.sin(time * 0.03) * 2);
			g2.setColor(new Color(255, 110, 20));
			g2.fillOval(cx - 4, cy - flameH, 8, flameH + 2);
			g2.setColor(new Color(255, 230, 100));
			g2.fillOval(cx - 2, cy - flameH + 2, 4, flameH - 1);
		}

		// ★ ゴール（2階へ登る大階段）
		void drawStairsGoal(Graphics2D g2, int x, int y, int s, long now)
		{
			// 階段の石段を4段描く
			for (int i = 0; i < 4; i++) {
				int stepY = y + 4 + i * ((s - 8) / 4);
				int shade = 190 - i * 25;
				g2.setColor(new Color(shade, shade - 10, shade - 25));
				g2.fillRect(x + 4, stepY, s - 8, (s - 8) / 4);
				g2.setColor(Color.DARK_GRAY);
				g2.drawRect(x + 4, stepY, s - 8, (s - 8) / 4);
			}
			// 上へ導く淡い金色の光
			int alpha = (int) (70 + 40 * Math.sin(now * 0.006));
			g2.setColor(new Color(255, 220, 90, alpha));
			g2.fillRect(x + 3, y + 3, s - 6, s - 6);
			g2.setColor(CARPET_GOLD);
			g2.drawRect(x + 3, y + 3, s - 7, s - 7);
		}

		// ★ お城風下部HUD
		void drawCastleHUD(Graphics2D g2, int mapW, int mapH, long now)
		{
			g2.setColor(new Color(24, 22, 32));
			g2.fillRect(0, mapH, mapW, TIME_AREA_HEIGHT);
			g2.setColor(CARPET_GOLD);
			g2.drawLine(0, mapH, mapW, mapH);
			g2.drawLine(0, mapH + 2, mapW, mapH + 2);

			double displaySeconds = clear
				? clearTime
				: (now - startTime) / 1000.0;

			g2.setColor(new Color(240, 230, 210));
			g2.setFont(new Font("Serif", Font.BOLD, 18));
			g2.drawString(String.format("TIME : %.1f s", displaySeconds), 16, mapH + 27);

			// 中央にエリア名表示
			g2.setColor(CARPET_GOLD);
			g2.drawString("1F - 城門・エントランス", mapW / 2 - 105, mapH + 27);

			// 右側に現在の階層
			g2.setColor(new Color(240, 230, 210));
			g2.drawString("FLOOR : " + floor + " F", mapW - 125, mapH + 27);
		}

		// キャラクター選択画面（お城の紋章風デザインに調整）
		void drawSelectScreen(Graphics2D g2)
		{
			int w = getWidth();
			int h = getHeight();

			g2.setColor(new Color(24, 22, 34));
			g2.fillRect(0, 0, w, h);

			// 外枠の装飾ライン
			g2.setColor(CARPET_GOLD);
			g2.drawRect(18, 18, w - 36, h - 36);

			g2.setColor(CARPET_GOLD);
			g2.setFont(new Font("Serif", Font.BOLD, 30));
			g2.drawString("CURSED CASTLE", w / 2 - 125, 100);

			g2.setColor(Color.WHITE);
			g2.setFont(new Font("SansSerif", Font.PLAIN, 17));
			g2.drawString("眠り姫を救う冒険者を選択してください（キー [1] 〜 [4]）", w / 2 - 220, 145);

			int boxSize = 110;
			int gap = 25;
			int totalWidth = boxSize * 4 + gap * 3;
			int startX = (w - totalWidth) / 2;
			int startY = 210;

			for (int i = 0; i < 4; i++)
			{
				int bx = startX + i * (boxSize + gap);

				g2.setColor(new Color(45, 42, 58));
				g2.fillRoundRect(bx, startY, boxSize, boxSize + 65, 12, 12);
				g2.setColor(CARPET_GOLD);
				g2.drawRoundRect(bx, startY, boxSize, boxSize + 65, 12, 12);

				drawChara(g2, i + 1, bx + 18, startY + 14, boxSize - 36, false);

				g2.setColor(Color.WHITE);
				g2.setFont(new Font("SansSerif", Font.BOLD, 15));
				g2.drawString(CHARA_NAMES[i], bx + 22, startY + boxSize + 15);

				g2.setColor(CARPET_GOLD);
				g2.setFont(new Font("Serif", Font.BOLD, 20));
				g2.drawString("[" + (i + 1) + "]", bx + 42, startY + boxSize + 45);
			}
		}

		// ★ 左右反転対応のキャラ描画メソッド
		void drawChara(Graphics2D g2, int num, int x, int y, int size, boolean flipLeft)
		{
			Image img = charaImages[num - 1];
			if (img != null)
			{
				if (flipLeft) {
					g2.drawImage(img, x + size, y, -size, size, this);
				} else {
					g2.drawImage(img, x, y, size, size, this);
				}
			}
			else
			{
				Color[] fallbackColors = {Color.RED, Color.CYAN, Color.ORANGE, Color.MAGENTA};
				g2.setColor(fallbackColors[num - 1]);
				g2.fillOval(x, y, size, size);
			}
		}

		@Override
		public void actionPerformed(ActionEvent e)
		{
			repaint();
		}

		@Override
		public void keyPressed(KeyEvent e)
		{
			int key = e.getKeyCode();

			if (isSelecting)
			{
				if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_4)
				{
					selectedChara = key - KeyEvent.VK_0;
					isSelecting = false;
					newMaze();
					repaint();
				}
				return;
			}

			if (clear && key == KeyEvent.VK_R)
			{
				newMaze();
				repaint();
				return;
			}

			if (clear) return;

			int nx = px, ny = py;
			switch (key)
			{
				case KeyEvent.VK_UP:    case KeyEvent.VK_W: ny--; break;
				case KeyEvent.VK_DOWN:  case KeyEvent.VK_S: ny++; break;
				case KeyEvent.VK_LEFT:  case KeyEvent.VK_A: nx--; facingLeft = true; break;
				case KeyEvent.VK_RIGHT: case KeyEvent.VK_D: nx++; facingLeft = false; break;
				default: return;
			}

			if (maze[ny][nx] != 1)
			{
				px = nx;
				py = ny;
				stepCount++; // 歩くたびに上下モーション切り替え
				if (maze[py][px] == 2)
				{
					clear = true;
					clearTime = (System.currentTimeMillis() - startTime) / 1000.0;
					timer.stop();
				}
				repaint();
			}
		}

		@Override public void keyReleased(KeyEvent e){}
		@Override public void keyTyped(KeyEvent e){}
	}
}
