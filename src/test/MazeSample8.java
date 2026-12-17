package src.test;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Point2D;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class MazeSample8 extends JFrame
{
	public MazeSample8()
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
		SwingUtilities.invokeLater(() -> new MazeSample8());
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

	class PatrolDrone extends Enemy {
		PatrolDrone(int col, int row) {
			super(col, row);
			int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
			int[] d = dirs[new Random().nextInt(4)];
			dx = d[0]; dy = d[1];
		}

		@Override
		void update(int[][] maze, int playerCol, int playerRow, Random rand) {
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
		final int PANEL_SIZE = 630;
		final int HUD_HEIGHT = 48;

		int rows = 15, cols = 15;
		int cellSize;
		int[][] maze;
		int px = 1, py = 1;

		// キャラクターの向き（元画像は右向きとして扱う）
		final int RIGHT = 0;
		final int LEFT  = 1;
		final int UP    = 2;
		final int DOWN  = 3;
		int direction = RIGHT;
		int stepCount = 0; // 移動回数（歩行時の上下揺れに使用）

		boolean clear = false;
		boolean gameOver = false;
		int floor = 0;
		int score = 0;

		// ★ 画像選択画面用の変数
		boolean isSelecting = true;
		int selectedChara = 1;
		final String[] IMAGE_FILES = {"mahotsukai_01.png", "oji.png", "yumitsukai.png", "daitenshi.png","panda.jpeg","fish.jpeg","dog.jpg","cat.jpg"};
		Image[] charaImages = new Image[8];

		javax.swing.Timer timer;
		long lastTickTime;
		long floorStartTime;
		double clearTime = 0.0;
		double timeLeft = 20.0;
		double scannerTimer = 0.0;
		double damageCooldown = 0.0;
		int enemyMoveCounter = 0;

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

			loadImages(); // ★ 画像の読み込み
			timer = new javax.swing.Timer(50, this);
			timer.start(); // ★ 選択画面でも背景の星を動かすためタイマー起動
		}

		// ★ 画像ファイルを読み込むメソッド
		void loadImages()
		{
			for (int i = 0; i < IMAGE_FILES.length; i++) {
				String path = "images/" + IMAGE_FILES[i];
				File file = new File(path);
				if (file.exists()) {
					charaImages[i] = new ImageIcon(file.getAbsolutePath()).getImage();
					System.out.println("画像読み込み成功: " + file.getAbsolutePath());
				} else {
					System.out.println("画像が見つかりません: " + file.getAbsolutePath());
				}
			}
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
			rows = Math.min(31, 13 + floor * 2);
			cols = rows;
			cellSize = PANEL_SIZE / cols;

			maze = MazeGenerator.generate(rows, cols);

			int breakCount = floor + 2;
			for (int i = 0; i < breakCount; i++) {
				int r = 2 + rand.nextInt(rows - 4);
				int c = 2 + rand.nextInt(cols - 4);
				if (maze[r][c] == 1) maze[r][c] = 0;
			}

			maze[rows - 2][cols - 2] = 2;
			px = 1;
			py = 1;
			direction = RIGHT;
			stepCount = 0;

			visited = new boolean[rows][cols];
			visited[py][px] = true;

			spawnEntities();

			if (floor > 1) {
				timeLeft = Math.min(35.0, timeLeft + 8.0);
			}
			scannerTimer = 0.0;
			damageCooldown = 0.0;
			clear = false;
			clearTime = 0.0;
			floorStartTime = System.currentTimeMillis();
			lastTickTime = floorStartTime;
			timer.start();
		}

		void spawnEntities()
		{
			items.clear();
			enemies.clear();

			List<Point> emptyCells = new ArrayList<>();
			for (int r = 1; r < rows - 1; r++) {
				for (int c = 1; c < cols - 1; c++) {
					if (maze[r][c] == 0 && (r + c > 5) && !(r == rows - 2 && c == cols - 2)) {
						emptyCells.add(new Point(c, r));
					}
				}
			}
			Collections.shuffle(emptyCells, rand);
			int idx = 0;

			int energyCount = 2 + floor / 2;
			for (int i = 0; i < energyCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				items.add(new SpaceItem(p.x, p.y, ItemType.ENERGY));
			}

			int scannerCount = 1 + floor / 3;
			for (int i = 0; i < scannerCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				items.add(new SpaceItem(p.x, p.y, ItemType.SCANNER));
			}

			int patrolCount = 1 + floor / 2;
			for (int i = 0; i < patrolCount && idx < emptyCells.size(); i++, idx++) {
				Point p = emptyCells.get(idx);
				enemies.add(new PatrolDrone(p.x, p.y));
			}

			int hunterCount = floor / 2;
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

			long now = System.currentTimeMillis();

			// 1. 宇宙背景＆星々（選択画面・ゲーム画面共通）
			g2.setColor(SPACE_BG);
			g2.fillRect(0, 0, PANEL_SIZE, PANEL_SIZE + HUD_HEIGHT);

			for (int i = 0; i < bgStars.size(); i++) {
				Point s = bgStars.get(i);
				int alpha = (int) (100 + 100 * Math.sin(now * 0.004 + i));
				g2.setColor(new Color(200, 230, 255, Math.max(0, Math.min(255, alpha))));
				g2.fillRect(s.x, s.y, (i % 4 == 0) ? 2 : 1, (i % 4 == 0) ? 2 : 1);
			}

			// ★ キャラ選択画面の描画
			if (isSelecting) {
				drawSelectScreen(g2);
				return;
			}

			int mapSize = cols * cellSize;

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

			// 5. プレイヤー描画（選んだ画像を描画＆発光エフェクト）
			int centerX = px * cellSize + cellSize / 2;
			int centerY = py * cellSize + cellSize / 2;

			if (damageCooldown <= 0 || (now / 100) % 2 == 0) {
				RadialGradientPaint playerGlow = new RadialGradientPaint(
					new Point2D.Float(centerX, centerY),
					cellSize * 0.9f,
					new float[]{0.0f, 1.0f},
					new Color[]{new Color(255, 200, 100, 140), new Color(255, 200, 100, 0)}
				);
				g2.setPaint(playerGlow);
				g2.fillOval(centerX - cellSize, centerY - cellSize, cellSize * 2, cellSize * 2);

				int pad = Math.max(2, cellSize / 10);
				int bobY = (stepCount % 2 == 1) ? -Math.max(1, cellSize / 14) : 0;
				drawChara(g2, selectedChara,
					px * cellSize + pad,
					py * cellSize + pad + bobY,
					cellSize - pad * 2,
					direction);
			}

			// 6. 視界制限
			if (!clear && !gameOver && scannerTimer <= 0) {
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

			g2.setFont(new Font("Monospaced", Font.BOLD, 15));
			g2.setColor(timeLeft <= 5.0 ? NEON_RED : NEON_CYAN);
			g2.drawString(String.format("ENERGY:%.1fs", Math.max(0, timeLeft)), 12, PANEL_SIZE + 30);

			double elapsed = (clear || gameOver) ? clearTime : (now - floorStartTime) / 1000.0;
			g2.setColor(Color.WHITE);
			g2.drawString(String.format("TIME:%.1fs", elapsed), 165, PANEL_SIZE + 30);

			g2.setColor(NEON_YELLOW);
			g2.drawString(String.format("SCORE:%05d", score), 310, PANEL_SIZE + 30);

			g2.setColor(NEON_GREEN);
			g2.drawString(String.format("SECTOR:%02dF", floor), 485, PANEL_SIZE + 30);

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
					? String.format("Clear Time: %.1fs  |  Press [R] to Next", clearTime)
					: "Final Score: " + score + "  |  Press [R] to Retry";
				g2.drawString(sub, 95, PANEL_SIZE / 2 + 28);
			}
		}

		// ★ 迷路前の画像（キャラクター）選択画面を描画
		void drawSelectScreen(Graphics2D g2)
		{
			g2.setColor(NEON_CYAN);
			g2.setFont(new Font("Monospaced", Font.BOLD, 32));
			g2.drawString("SELECT YOUR UNIT", PANEL_SIZE / 2 - 155, 95);

			g2.setColor(Color.WHITE);
			g2.setFont(new Font("SansSerif", Font.PLAIN, 18));
			g2.drawString("数字キー [1] 〜 [8] を押してキャラクターを選択", PANEL_SIZE / 2 - 195, 135);

			int boxSize = 105;
			int gapX = 25;
			int gapY = 55;
			int totalWidth = boxSize * 4 + gapX * 3; // ★ gap を gapX に修正
			int startX = (PANEL_SIZE - totalWidth) / 2;
			int startY = 180;

			for (int i = 0; i < 8; i++) {
				int col = i % 4;
				int row = i / 4;

				int bx = startX + col * (boxSize + gapX);
				int by = startY + row * (boxSize + gapY); // ★ bx ではなく by に修正

				g2.setColor(WALL_FILL);
				g2.fillRoundRect(bx, by, boxSize, boxSize + 40, 16, 16);
				g2.setColor(NEON_CYAN);
				g2.drawRoundRect(bx, by, boxSize, boxSize + 40, 16, 16);

				drawChara(g2, i + 1, bx + 16, by + 14, boxSize - 32);

				g2.setColor(NEON_YELLOW);
				g2.setFont(new Font("Monospaced", Font.BOLD, 20));
				g2.drawString("[" + (i + 1) + "]", bx + 34, by + boxSize + 28);
			}
		}

		// ★ 選択番号の画像（画像がない場合はネオン図形）を描画する共通メソッド
		// 選択画面では右向きで表示するための4引数版
		void drawChara(Graphics2D g2, int num, int x, int y, int size)
		{
			drawChara(g2, num, x, y, size, RIGHT);
		}

		// ★ 向きを反映してキャラクターを描画する
		// 元画像が右向きの場合：左右反転＋90度回転で4方向を表現
		void drawChara(Graphics2D g2, int num, int x, int y, int size, int dir)
		{
			Image img = charaImages[num - 1];
			if (img != null) {
				Graphics2D g = (Graphics2D) g2.create();
				double cx = x + size / 2.0;
				double cy = y + size / 2.0;
				g.translate(cx, cy);

				switch (dir) {
					case LEFT:
						g.scale(-1.0, 1.0);
						break;
					case UP:
						g.rotate(-Math.PI / 2.0);
						break;
					case DOWN:
						g.rotate(Math.PI / 2.0);
						break;
					case RIGHT:
					default:
						break;
				}

				g.drawImage(img, -size / 2, -size / 2, size, size, this);
				g.dispose();
			} else {
				Color[] colors = {
					NEON_ORANGE, NEON_CYAN, NEON_GREEN, new Color(220, 100, 255),
					NEON_YELLOW, NEON_RED, new Color(100, 160, 255), Color.PINK
				};
				g2.setColor(colors[num - 1]);
				g2.fillOval(x + 2, y + 2, size - 4, size - 4);
				g2.setColor(Color.WHITE);
				g2.drawOval(x + 2, y + 2, size - 4, size - 4);
			}
		}

		void checkCollisions()
		{
			for (SpaceItem item : items) {
				if (!item.collected && item.col == px && item.row == py) {
					item.collected = true;
					if (item.type == ItemType.ENERGY) {
						timeLeft += 6.0;
						score += 150;
					} else if (item.type == ItemType.SCANNER) {
						scannerTimer = 4.0;
						score += 200;
					}
				}
			}

			if (damageCooldown <= 0) {
				for (Enemy enemy : enemies) {
					if (enemy.col == px && enemy.row == py) {
						timeLeft -= 5.0;
						damageCooldown = 1.5;
						if (timeLeft <= 0) {
							timeLeft = 0;
							clearTime = (System.currentTimeMillis() - floorStartTime) / 1000.0;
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

			// ★ 選択画面中：1〜4キーで決定して迷路スタート
			// ★ 選択画面中：1〜8キー（テンキーも対応）で決定して迷路スタート
			if (isSelecting) {
				if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_8) {
					selectedChara = key - KeyEvent.VK_0;
					isSelecting = false;
					startNewGame();
					repaint();
				} else if (key >= KeyEvent.VK_NUMPAD1 && key <= KeyEvent.VK_NUMPAD8) {
					selectedChara = key - KeyEvent.VK_NUMPAD0;
					isSelecting = false;
					startNewGame();
					repaint();
				}
				return;
			}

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
				case KeyEvent.VK_UP:
				case KeyEvent.VK_W:
					ny--;
					direction = UP;
					break;
				case KeyEvent.VK_DOWN:
				case KeyEvent.VK_S:
					ny++;
					direction = DOWN;
					break;
				case KeyEvent.VK_LEFT:
				case KeyEvent.VK_A:
					nx--;
					direction = LEFT;
					break;
				case KeyEvent.VK_RIGHT:
				case KeyEvent.VK_D:
					nx++;
					direction = RIGHT;
					break;
				default:
					return;
			}

			// 壁にぶつかっても、押した方向を向く
			if (maze[ny][nx] != 1) {
				px = nx;
				py = ny;
				stepCount++;
				visited[py][px] = true;
				checkCollisions();

				if (!gameOver && maze[py][px] == 2) {
					clear = true;
					clearTime = (System.currentTimeMillis() - floorStartTime) / 1000.0;
					score += (int) (timeLeft * 50) + floor * 300;
				}
				repaint();
			} else {
				// 移動できなくても向きだけは更新して画面に反映
				repaint();
			}
		}

		@Override public void keyReleased(KeyEvent e){}
		@Override public void keyTyped(KeyEvent e){}

		@Override
		public void actionPerformed(ActionEvent e)
		{
			// ★ 選択画面中は星だけ瞬かせてタイマーを減らさない
			if (isSelecting) {
				repaint();
				return;
			}

			long now = System.currentTimeMillis();
			double dt = (now - lastTickTime) / 1000.0;
			lastTickTime = now;

			if (!clear && !gameOver) {
				timeLeft -= dt;
				if (timeLeft <= 0) {
					timeLeft = 0;
					clearTime = (now - floorStartTime) / 1000.0;
					gameOver = true;
				}
				if (scannerTimer > 0) scannerTimer -= dt;
				if (damageCooldown > 0) damageCooldown -= dt;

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

