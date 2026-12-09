package src.test;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class MazeSample3 extends JFrame
{
	public MazeSample3()
	{
		setTitle("NEON SPACE MAZE");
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
		SwingUtilities.invokeLater(() -> new MazeSample3());
	}

	/********************************************************
		MyJPanel:パネル
	*********************************************************/
	public class MyJPanel extends JPanel implements KeyListener, ActionListener
	{
		int rows = 21, cols = 21;        // 必ず奇数
		int[][] maze;
		final int SIZE = 30;             // 1マスの大きさ(px)
		int px = 1, py = 1;              // プレイヤーの位置(列, 行)
		final int TIME_AREA_HEIGHT = 40; // 下部タイマー欄の高さ(px)
		boolean clear = false;

		javax.swing.Timer timer;
		long startTime;                  // 計測開始時刻(ミリ秒)
		double clearTime = 0.0;          // クリア時の経過秒数
		int floor = 0;

		// ★ SF・宇宙演出用の追加データ
		boolean[][] visited;             // 通った道の記録（光の足跡用）
		List<Point> bgStars = new ArrayList<>(); // 背景に瞬く星々
		final int VISION_RADIUS = 4;     // 視界の広さ（マス数）

		// ★ SFカラーパレット
		final Color SPACE_BG    = new Color(8, 12, 26);     // 深い宇宙の紺色
		final Color WALL_FILL   = new Color(15, 25, 48);    // 壁の内側
		final Color NEON_CYAN   = new Color(0, 240, 255);   // ネオンシアン（壁の輪郭）
		final Color NEON_GREEN  = new Color(50, 255, 130);  // ネオングリーン（ゴール）
		final Color NEON_ORANGE = new Color(255, 110, 40);  // 探査機コア（プレイヤー）

		public MyJPanel()
		{
			setPreferredSize(new Dimension(
				cols * SIZE,
				rows * SIZE + TIME_AREA_HEIGHT));

			setFocusable(true);
			addKeyListener(this);

			// アニメーションを滑らかにするため 50ms に短縮
			timer = new javax.swing.Timer(50, this);

			// 背景の星をランダム生成
			Random rand = new Random();
			for (int i = 0; i < 90; i++) {
				bgStars.add(new Point(rand.nextInt(cols * SIZE), rand.nextInt(rows * SIZE)));
			}

			newMaze();
		}

		// 新しい迷路を作ってスタートに戻す
		void newMaze()
		{
			floor++;
			maze = MazeGenerator.generate(rows, cols);
			maze[rows - 2][cols - 2] = 2;    // ゴール
			px = 1;
			py = 1;

			visited = new boolean[rows][cols];
			visited[py][px] = true;

			clear = false;
			clearTime = 0.0;
			startTime = System.currentTimeMillis();
			timer.start();
		}

		@Override
		public void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			Graphics2D g2 = (Graphics2D) g;
			// アンチエイリアス（円や線を滑らかにする）
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			int mapWidth = cols * SIZE;
			int mapHeight = rows * SIZE;

			// 1. 漆黒の宇宙背景＆瞬く星々
			g2.setColor(SPACE_BG);
			g2.fillRect(0, 0, mapWidth, mapHeight);

			long now = System.currentTimeMillis();
			for (int i = 0; i < bgStars.size(); i++) {
				Point s = bgStars.get(i);
				// 星ごとに少しずつ明滅させる
				int alpha = (int) (100 + 100 * Math.sin(now * 0.004 + i));
				g2.setColor(new Color(200, 230, 255, Math.max(0, Math.min(255, alpha))));
				int starSize = (i % 4 == 0) ? 2 : 1;
				g2.fillRect(s.x, s.y, starSize, starSize);
			}

			// 2. 迷路（床のグリッド・軌跡・ネオン壁・ワープゲート風ゴール）の描画
			for (int row = 0; row < rows; row++)
			{
				for (int col = 0; col < cols; col++)
				{
					int x = col * SIZE;
					int y = row * SIZE;

					if (maze[row][col] == 1)
					{
						// SFサイバー壁（暗いパネル＋ネオン枠線）
						g2.setColor(WALL_FILL);
						g2.fillRect(x + 1, y + 1, SIZE - 2, SIZE - 2);
						g2.setColor(new Color(0, 240, 255, 160));
						g2.drawRect(x + 1, y + 1, SIZE - 3, SIZE - 3);
					}
					else
					{
						// 通路の薄いグリッド線
						g2.setColor(new Color(0, 240, 255, 22));
						g2.drawRect(x, y, SIZE, SIZE);

						// 一度通った場所には光の軌跡（航跡）を残す
						if (visited[row][col]) {
							g2.setColor(new Color(0, 200, 255, 45));
							g2.fillOval(x + SIZE / 2 - 3, y + SIZE / 2 - 3, 6, 6);
						}

						// ゴール（回転・脈動するワープゲート風）
						if (maze[row][col] == 2) {
							float pulse = (float) (0.7 + 0.3 * Math.sin(now * 0.008));
							g2.setColor(new Color(50, 255, 130, (int) (70 * pulse)));
							g2.fillOval(x + 1, y + 1, SIZE - 2, SIZE - 2);
							g2.setColor(NEON_GREEN);
							g2.setStroke(new BasicStroke(2f));
							g2.drawOval(x + 5, y + 5, SIZE - 10, SIZE - 10);
							g2.setStroke(new BasicStroke(1f));
						}
					}
				}
			}

			// 3. プレイヤー（発光オーラを纏った宇宙探査機）
			int centerX = px * SIZE + SIZE / 2;
			int centerY = py * SIZE + SIZE / 2;

			// 外側の発光グロー（放射グラデーション）
			RadialGradientPaint playerGlow = new RadialGradientPaint(
				new Point2D.Float(centerX, centerY),
				SIZE * 0.9f,
				new float[]{0.0f, 1.0f},
				new Color[]{new Color(255, 140, 50, 180), new Color(255, 140, 50, 0)}
			);
			g2.setPaint(playerGlow);
			g2.fillOval(centerX - SIZE, centerY - SIZE, SIZE * 2, SIZE * 2);

			// コア部分
			g2.setColor(NEON_ORANGE);
			g2.fillOval(px * SIZE + 5, py * SIZE + 5, SIZE - 10, SIZE - 10);
			g2.setColor(Color.WHITE);
			g2.fillOval(px * SIZE + 9, py * SIZE + 9, SIZE - 18, SIZE - 18);

			// 4. 視界制限（クリア前のみ：周囲だけ照らすスポットライト暗闇）
			if (!clear)
			{
				float visionPx = VISION_RADIUS * SIZE;
				RadialGradientPaint fog = new RadialGradientPaint(
					new Point2D.Float(centerX, centerY),
					visionPx,
					new float[]{0.0f, 0.65f, 1.0f},
					new Color[]{
						new Color(5, 8, 18, 0),    // 中心は完全に透明
						new Color(5, 8, 18, 170),  // 少し離れると薄暗い
						new Color(5, 8, 18, 250)   // 視界外はほぼ真っ暗（うっすら星が見える程度）
					}
				);
				g2.setPaint(fog);
				g2.fillRect(0, 0, mapWidth, mapHeight);
			}

			// 5. 下部HUD（宇宙船の計器パネル風ステータスバー）
			g2.setColor(new Color(12, 18, 36));
			g2.fillRect(0, mapHeight, mapWidth, TIME_AREA_HEIGHT);
			g2.setColor(NEON_CYAN);
			g2.drawLine(0, mapHeight, mapWidth, mapHeight);

			double displaySeconds = clear
				? clearTime
				: (now - startTime) / 1000.0;
			String timeText = String.format("TIME // %.1f s", displaySeconds);

			g2.setColor(NEON_CYAN);
			g2.setFont(new Font("Monospaced", Font.BOLD, 18));
			g2.drawString(timeText, 14, mapHeight + 26);

			String floorText = String.format("SECTOR // %02d F", floor);
			g2.drawString(floorText, mapWidth - 165, mapHeight + 26);

			// 6. クリア表示（半透明オーバーレイ＋ネオンテキスト）
			if (clear)
			{
				g2.setColor(new Color(5, 10, 25, 170));
				g2.fillRect(0, mapHeight / 2 - 55, mapWidth, 100);
				g2.setColor(NEON_GREEN);
				g2.drawLine(0, mapHeight / 2 - 55, mapWidth, mapHeight / 2 - 55);
				g2.drawLine(0, mapHeight / 2 + 45, mapWidth, mapHeight / 2 + 45);

				g2.setFont(new Font("Monospaced", Font.BOLD, 34));
				g2.drawString("SECTOR CLEARED!", 45, mapHeight / 2 - 8);
				g2.setColor(Color.WHITE);
				g2.setFont(new Font("Monospaced", Font.PLAIN, 18));
				g2.drawString("Press [R] to Warp Next Sector", 45, mapHeight / 2 + 25);
			}
		}

		@Override
		public void keyPressed(KeyEvent e)
		{
			int key = e.getKeyCode();

			// クリア済みのときだけ Rキーで次の迷路＆タイマーリセット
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
				case KeyEvent.VK_UP:    ny--; break;
				case KeyEvent.VK_DOWN:  ny++; break;
				case KeyEvent.VK_LEFT:  nx--; break;
				case KeyEvent.VK_RIGHT: nx++; break;
				default: return;
			}

			if (maze[ny][nx] != 1)           // 壁でなければ移動
			{
				px = nx;
				py = ny;
				visited[py][px] = true;      // 通った記録をつける

				if (maze[py][px] == 2) {
					clear = true;
					clearTime = (System.currentTimeMillis() - startTime) / 1000.0; // ★クリアタイム確定
				}
				repaint();
			}
		}

		@Override public void keyReleased(KeyEvent e){}
		@Override public void keyTyped(KeyEvent e){}
		@Override
		public void actionPerformed(java.awt.event.ActionEvent e)
		{
			repaint();
		}
	}
}