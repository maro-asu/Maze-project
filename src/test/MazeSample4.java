package src.test;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class MazeSample4 extends JFrame
{
	public MazeSample4()
	{
		setTitle("NEON SPACE MAZE // SECTOR DIVE");
		setDefaultCloseOperation(EXIT_ON_CLOSE);

		MyJPanel myJPanel = new MyJPanel();
		Container c = getContentPane();
		c.add(myJPanel);
		pack();
		setLocationRelativeTo(null);
		setVisible(true);
		myJPanel.requestFocusInWindow();
	}

	public static void main(String[] args)
	{
		SwingUtilities.invokeLater(() -> new MazeSample4());
	}

	/********************************************************
		オブジェクト指向設計：アイテム＆敵クラス群
	*********************************************************/
	enum ItemType { ENERGY, SCANNER }

	class SpaceItem {
		int col, row;
		ItemType type;
		boolean collected = false;

		SpaceItem(int col, int row, ItemType type) {
			this.col = col;
			this.row = row;
			this.type = type;
		}
	}

	// 敵の基底クラス（共通の座標・移動ロジック）
	abstract class Enemy {
		int col, row;
		int dx = 0, dy = 0;

		Enemy(int col, int row) {
			this.col = col;
			this.row = row;
		}

		abstract void update(int[][] maze, int playerCol, int playerRow, Random rand);
		abstract void draw(Graphics2D g2, int size, long now);

		boolean canMove(int[][] maze, int c, int r) {
			return r >= 0 && r < maze.length && c >= 0 && c < maze[0].length && maze[r][c] != 1;
		}
	}

	// 敵1：通路を巡回する警備ドローン（紫）
	class PatrolDrone extends Enemy {
		PatrolDrone(int col, int row) {
			super(col, row);
			int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
			int[] d = dirs[new Random().nextInt(4)];
			dx = d[0]; dy = d[1];
		}

		@Override
		void update(int[][] maze, int playerCol, int playerRow, Random rand) {
			// 進めない、またはたまに気まぐれで方向転換
			if (!canMove(maze, col + dx, row + dy) || rand.nextInt(5) == 0) {
				List<int[]> validDirs = new ArrayList<>();
				int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
				for (int[] d : dirs) {
					if (canMove(maze, col + d[0], row + d[1])) validDirs.add(d);
				}
				if (!validDirs.isEmpty()) {
					int[] chosen = validDirs.get(rand.nextInt(validDirs.size()));
					dx = chosen[0]; dy = chosen[1];
				}
			}
			if (canMove(maze, col + dx, row + dy)) {
				col += dx;
				row += dy;
			}
		}

		@Override
		void draw(Graphics2D g2, int size, long now) {
			int cx = col * size + size / 2;
			int cy = row * size + size / 2;
			int r = size / 3;
			g2.setColor(new Color(200, 60, 255));
			Polygon tri = new Polygon(
				new int[]{cx, cx - r, cx + r},
				new int[]{cy - r, cy + r, cy + r},
				3
			);
			g2.fillPolygon(tri);
			g2.setColor(Color.WHITE);
			g2.drawPolygon(tri);
		}
	}

	// 敵2：近づくと追尾してくるハンター（赤）
	class HunterSeeker extends Enemy {
		HunterSeeker(int col, int row) { super(col, row); }

		@Override
		void update(int[][] maze, int playerCol, int playerRow, Random rand) {
			int dist = Math.abs(playerCol - col) + Math.abs(playerRow - row);
			int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
			List<int[]> validDirs = new ArrayList<>();
			for (int[] d : dirs) {
				if (canMove(maze, col + d[0], row + d[1])) validDirs.add(d);
			}
			if (validDirs.isEmpty()) return;

			// 距離7マス以内ならプレイヤーに近づく方向を優先
			if (dist <= 7) {
				int[] best = validDirs.get(0);
				int minDist = Integer.MAX_VALUE;
				for (int[] d : validDirs) {
					int nd = Math.abs(playerCol - (col + d[0])) + Math.abs(playerRow - (row + d[1]));
					if (nd < minDist) {
						minDist = nd;
						best = d;
					}
				}
				col += best[0];
				row += best[1];
			} else {
				int[] chosen = validDirs.get(rand.nextInt(validDirs.size()));
				col += chosen[0];
				row += chosen[1];
			}
		}

		@Override
		void draw(Graphics2D g2, int size, long now) {
			int cx = col * size + size / 2;
			int cy = row * size + size / 2;
			int r = size / 3;
			g2.setColor(new Color(255, 40, 80));
			g2.fillRect(cx - r + 2, cy - r + 2, (r - 2) * 2, (r - 2) * 2);
			g2.setColor(new Color(255, 200, 200));
			g2.drawOval(cx - r, cy - r, r * 2, r * 2);
		}
	}

	/********************************************************
		MyJPanel:メインパネル
	*********************************************************/
	public class MyJPanel extends JPanel implements KeyListener, ActionListener
	{
		final int PANEL_SIZE = 630;      // 迷路描画エリアの固定サイズ(px)
		final int HUD_HEIGHT = 48;       // 下部ステータスバー高さ(px)

		int rows = 15, cols = 15;        // 階層ごとに拡大（必ず奇数）
		int cellSize;                    // rowsに応じて自動計算
		int[][] maze;
		int px = 1, py = 1;

		boolean clear = false;
		boolean gameOver = false;
		int floor = 0;
		int score = 0;

		javax.swing.Timer timer;
		long lastTickTime;
		double timeLeft = 20.0;          // 残り制限時間(秒)
		double scannerTimer = 0.0;       // スキャナー（全体透視）の残り時間
		double damageCooldown = 0.0;     // ダメージ後の無敵時間
		int enemyMoveCounter = 0;        // 敵の移動速度調整用

		boolean[][] visited;
		List<Point> bgStars = new ArrayList<>();
		List<SpaceItem> items = new ArrayList<>();
		List<Enemy> enemies = new ArrayList<>();
		Random rand = new Random();

		// SFカラーパレット
		final Color SPACE_BG    = new Color(8, 12, 26);
		final Color WALL_FILL   = new Color(15, 25, 48);
		final Color NEON_CYAN   = new Color(0, 240, 255);
		final Color NEON_GREEN  = new Color(50, 255, 130);
		final Color NEON_ORANGE = new Color(255, 110, 40);
		final Color NEON_YELLOW = new Color(255, 220, 50);
		final Color NEON_RED    = new Color(255, 50, 80);

		public MyJPanel()
		{
			setPreferredSize(new Dimension(PANEL_SIZE, PANEL_SIZE + HUD_HEIGHT));
			setFocusable(true);
			addKeyListener(this);

			for (int i = 0; i < 100; i++) {
				bgStars.add(new Point(rand.nextInt(PANEL_SIZE), rand.nextInt(PANEL_SIZE)));
			}

			timer = new javax.swing.Timer(50, this);
			startNewGame();
		}

		void startNewGame()
		{
			floor = 0;
			score = 0;
			timeLeft = 22.0;
			gameOver = false;
			nextFloor();
		}

		void nextFloor()
		{
			floor++;
			// 階層に応じて迷路を広くする（15 -> 17 -> 19 ... 最大31）
			rows = Math.min(31, 13 + floor * 2);
			cols = rows;
			cellSize = PANEL_SIZE / cols;

			maze = MazeGenerator.generate(rows, cols);

			// ★ゲーム性UP：壁を数カ所壊して「ループ通路」を作り、敵と駆け引きできるようにする
			int breakCount = floor + 2;
			for (int i = 0; i < breakCount; i++) {
				int r = 2 + rand.nextInt(rows - 4);
				int c = 2 + rand.nextInt(cols - 4);
				if (maze[r][c] == 1) maze[r][c] = 0;
			}

			maze[rows - 2][cols - 2] = 2; // ゴール
			px = 1;
			py = 1;

			visited = new boolean[rows][cols];
			visited[py][px] = true;

			// アイテムと敵の配置
			spawnEntities();

			// 階層クリアごとに少し時間ボーナス
			if (floor > 1) {
				timeLeft = Math.min(35.0, timeLeft + 8.0);
			}
			scannerTimer = 0.0;
			damageCooldown = 0.0;
			clear = false;
			lastTickTime = System.currentTimeMillis();
			timer.start();
		}

		void spawnEntities()
		{
			items.clear();
			enemies.clear();

			List<Point> emptyCells = new ArrayList<>();
			for (int r = 1; r < rows - 1; r++) {
				for (int c = 1; c < cols - 1; c++) {
					// スタート付近とゴール地点は除外
					if (maze[r][c] == 0 && (r + c > 5) && !(r == rows - 2 && c == cols - 2)) {
						emptyCells.add(new Point(c, r));
					}
				}
			}
			Collections.shuffle(emptyCells, rand);
			int idx = 0;

			// エネルギー回復アイテム配置
			int energyCount = 2 + floor / 2;
			for (int i = 0; i < energyCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				items.add(new SpaceItem(p.x, p.y, ItemType.ENERGY));
			}

			// スキャナー（全体視界）アイテム配置
			int scannerCount = 1 + floor / 3;
			for (int i = 0; i < scannerCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				items.add(new SpaceItem(p.x, p.y, ItemType.SCANNER));
			}

			// 敵の配置（階層が上がると数も種類も増える）
			int patrolCount = 1 + floor / 2;
			for (int i = 0; i < patrolCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				enemies.add(new PatrolDrone(p.x, p.y));
			}

			int hunterCount = floor / 2; // 2階から追跡型が出現
			for (int i = 0; i < hunterCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				enemies.add(new HunterSeeker(p.x, p.y));
			}
		}

		@Override
		public void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			Graphics2D g2 = (Graphics2D) g;
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			int mapSize = cols * cellSize;
			long now = System.currentTimeMillis();

			// 1. 宇宙背景＆星々
			g2.setColor(SPACE_BG);
			g2.fillRect(0, 0, PANEL_SIZE, PANEL_SIZE);

			for (int i = 0; i < bgStars.size(); i++) {
				Point s = bgStars.get(i);
				int alpha = (int) (100 + 100 * Math.sin(now * 0.004 + i));
				g2.setColor(new Color(200, 230, 255, Math.max(0, Math.min(255, alpha))));
				g2.fillRect(s.x, s.y, (i % 4 == 0) ? 2 : 1, (i % 4 == 0) ? 2 : 1);
			}

			// 2. 迷路描画
			for (int row = 0; row < rows; row++) {
				for (int col = 0; col < cols; col++) {
					int x = col * cellSize;
					int y = row * cellSize;

					if (maze[row][col] == 1) {
						g2.setColor(WALL_FILL);
						g2.fillRect(x + 1, y + 1, cellSize - 2, cellSize - 2);
						g2.setColor(new Color(0, 240, 255, 150));
						g2.drawRect(x + 1, y + 1, cellSize - 3, cellSize - 3);
					} else {
						g2.setColor(new Color(0, 240, 255, 20));
						g2.drawRect(x, y, cellSize, cellSize);

						if (visited[row][col]) {
							g2.setColor(new Color(0, 200, 255, 50));
							int dot = Math.max(4, cellSize / 5);
							g2.fillOval(x + (cellSize - dot) / 2, y + (cellSize - dot) / 2, dot, dot);
						}

						if (maze[row][col] == 2) {
							float pulse = (float) (0.7 + 0.3 * Math.sin(now * 0.008));
							g2.setColor(new Color(50, 255, 130, (int) (80 * pulse)));
							g2.fillOval(x + 1, y + 1, cellSize - 2, cellSize - 2);
							g2.setColor(NEON_GREEN);
							g2.drawOval(x + 4, y + 4, cellSize - 8, cellSize - 8);
						}
					}
				}
			}

			// 3. アイテム描画
			for (SpaceItem item : items) {
				if (item.collected) continue;
				int cx = item.col * cellSize + cellSize / 2;
				int cy = item.row * cellSize + cellSize / 2;
				int r = Math.max(4, cellSize / 4);

				if (item.type == ItemType.ENERGY) {
					g2.setColor(NEON_CYAN);
					Polygon diamond = new Polygon(
						new int[]{cx, cx + r, cx, cx - r},
						new int[]{cy - r, cy, cy + r, cy}, 4);
					g2.fillPolygon(diamond);
				} else {
					g2.setColor(NEON_YELLOW);
					g2.drawOval(cx - r, cy - r, r * 2, r * 2);
					g2.fillOval(cx - r / 2, cy - r / 2, r, r);
				}
			}

			// 4. 敵描画
			for (Enemy enemy : enemies) {
				enemy.draw(g2, cellSize, now);
			}

			// 5. プレイヤー描画（ダメージ無敵中は点滅）
			int centerX = px * cellSize + cellSize / 2;
			int centerY = py * cellSize + cellSize / 2;

			if (damageCooldown <= 0 || (now / 100) % 2 == 0) {
				RadialGradientPaint playerGlow = new RadialGradientPaint(
					new Point2D.Float(centerX, centerY),
					cellSize * 0.9f,
					new float[]{0.0f, 1.0f},
					new Color[]{new Color(255, 140, 50, 180), new Color(255, 140, 50, 0)}
				);
				g2.setPaint(playerGlow);
				g2.fillOval(centerX - cellSize, centerY - cellSize, cellSize * 2, cellSize * 2);

				g2.setColor(NEON_ORANGE);
				int pad = Math.max(3, cellSize / 6);
				g2.fillOval(px * cellSize + pad, py * cellSize + pad, cellSize - pad * 2, cellSize - pad * 2);
				g2.setColor(Color.WHITE);
				g2.fillOval(px * cellSize + pad * 2, py * cellSize + pad * 2,
					Math.max(2, cellSize - pad * 4), Math.max(2, cellSize - pad * 4));
			}

			// 6. 視界制限（クリア後・ゲームオーバー後・スキャナー発動中は解除）
			if (!clear && !gameOver && scannerTimer <= 0) {
				// 階層が深くなるほど少し視界が狭くなる
				double visionCells = Math.max(2.8, 4.5 - floor * 0.2);
				float visionPx = (float) (visionCells * cellSize);
				RadialGradientPaint fog = new RadialGradientPaint(
					new Point2D.Float(centerX, centerY),
					visionPx,
					new float[]{0.0f, 0.65f, 1.0f},
					new Color[]{
						new Color(5, 8, 18, 0),
						new Color(5, 8, 18, 175),
						new Color(5, 8, 18, 250)
					}
				);
				g2.setPaint(fog);
				g2.fillRect(0, 0, mapSize, mapSize);
			}

			// 7. 下部HUD（計器パネル）
			g2.setColor(new Color(12, 18, 36));
			g2.fillRect(0, PANEL_SIZE, PANEL_SIZE, HUD_HEIGHT);
			g2.setColor(NEON_CYAN);
			g2.drawLine(0, PANEL_SIZE, PANEL_SIZE, PANEL_SIZE);

			g2.setFont(new Font("Monospaced", Font.BOLD, 17));
			// 残り時間（5秒以下で赤く警告）
			g2.setColor(timeLeft <= 5.0 ? NEON_RED : NEON_CYAN);
			g2.drawString(String.format("ENERGY: %.1fs", Math.max(0, timeLeft)), 14, PANEL_SIZE + 30);

			g2.setColor(NEON_YELLOW);
			g2.drawString(String.format("SCORE: %05d", score), 225, PANEL_SIZE + 30);

			g2.setColor(NEON_GREEN);
			g2.drawString(String.format("SECTOR: %02dF", floor), 455, PANEL_SIZE + 30);

			// 8. クリア／ゲームオーバー画面
			if (clear || gameOver) {
				g2.setColor(new Color(5, 10, 25, 190));
				g2.fillRect(0, PANEL_SIZE / 2 - 65, PANEL_SIZE, 130);

				Color theme = clear ? NEON_GREEN : NEON_RED;
				g2.setColor(theme);
				g2.drawLine(0, PANEL_SIZE / 2 - 65, PANEL_SIZE, PANEL_SIZE / 2 - 65);
				g2.drawLine(0, PANEL_SIZE / 2 + 65, PANEL_SIZE, PANEL_SIZE / 2 + 65);

				g2.setFont(new Font("Monospaced", Font.BOLD, 34));
				g2.drawString(clear ? "SECTOR CLEARED!" : "ENERGY DEPLETED...", 110, PANEL_SIZE / 2 - 15);

				g2.setColor(Color.WHITE);
				g2.setFont(new Font("Monospaced", Font.PLAIN, 18));
				String sub = clear
					? "Press [R] to Dive Next Sector"
					: "Final Score: " + score + "  |  Press [R] to Retry";
				g2.drawString(sub, 110, PANEL_SIZE / 2 + 28);
			}
		}

		// アイテム取得＆敵との接触判定
		void checkCollisions()
		{
			for (SpaceItem item : items) {
				if (!item.collected && item.col == px && item.row == py) {
					item.collected = true;
					if (item.type == ItemType.ENERGY) {
						timeLeft += 6.0;
						score += 150;
					} else if (item.type == ItemType.SCANNER) {
						scannerTimer = 4.0; // 4秒間全体マップが見える
						score += 200;
					}
				}
			}

			if (damageCooldown <= 0) {
				for (Enemy enemy : enemies) {
					if (enemy.col == px && enemy.row == py) {
						timeLeft -= 5.0;      // エネルギー減少
						damageCooldown = 1.5; // 1.5秒間無敵
						if (timeLeft <= 0) {
							timeLeft = 0;
							gameOver = true;
						}
						break;
					}
				}
			}
		}

		@Override
		public void keyPressed(KeyEvent e)
		{
			int key = e.getKeyCode();

			if (clear && key == KeyEvent.VK_R) {
				nextFloor();
				repaint();
				return;
			}
			if (gameOver && key == KeyEvent.VK_R) {
				startNewGame();
				repaint();
				return;
			}
			if (clear || gameOver) return;

			int nx = px, ny = py;
			switch (key) {
				case KeyEvent.VK_UP:    case KeyEvent.VK_W: ny--; break;
				case KeyEvent.VK_DOWN:  case KeyEvent.VK_S: ny++; break;
				case KeyEvent.VK_LEFT:  case KeyEvent.VK_A: nx--; break;
				case KeyEvent.VK_RIGHT: case KeyEvent.VK_D: nx++; break;
				default: return;
			}

			if (maze[ny][nx] != 1) {
				px = nx;
				py = ny;
				visited[py][px] = true;
				checkCollisions();

				if (!gameOver && maze[py][px] == 2) {
					clear = true;
					score += (int) (timeLeft * 50) + floor * 300;
				}
				repaint();
			}
		}

		@Override public void keyReleased(KeyEvent e){}
		@Override public void keyTyped(KeyEvent e){}

		@Override
		public void actionPerformed(ActionEvent e)
		{
			long now = System.currentTimeMillis();
			double dt = (now - lastTickTime) / 1000.0;
			lastTickTime = now;

			if (!clear && !gameOver) {
				timeLeft -= dt;
				if (timeLeft <= 0) {
					timeLeft = 0;
					gameOver = true;
				}
				if (scannerTimer > 0) scannerTimer -= dt;
				if (damageCooldown > 0) damageCooldown -= dt;

				// 敵の移動（約0.4秒ごとに1マス移動。階層が上がると少し速くなる）
				enemyMoveCounter++;
				int moveInterval = Math.max(4, 9 - floor / 2);
				if (enemyMoveCounter >= moveInterval) {
					enemyMoveCounter = 0;
					for (Enemy enemy : enemies) {
						enemy.update(maze, px, py, rand);
					}
					checkCollisions();
				}
			}
			repaint();
		}
	}
}