package src.test;

import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class MazeSample5 extends JFrame
{
	public MazeSample5()
	{
		setTitle("Maze Game");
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
		SwingUtilities.invokeLater(() -> new MazeSample5());
	}

	/********************************************************
		MyJPanel:パネル
	*********************************************************/
	public class MyJPanel extends JPanel implements KeyListener, ActionListener
	{
		int rows = 21, cols = 21;        // 必ず奇数
		int[][] maze;
		final int SIZE = 30;             // 1マスの大きさ(px)
		final int TIME_AREA_HEIGHT = 35; // 下部タイマー欄の高さ(px)
		int px = 1, py = 1;              // プレイヤーの位置(列, 行)
		boolean clear = false;

		int floor = 0;                   // 現在の階層（newMazeで1になる）
		int selectedChara = 1;           // ★ 選んだキャラ番号（1〜4）
		boolean isSelecting = true;      // ★ 起動時はキャラ選択画面からスタート

		// ★ 4種類の画像ファイル名と画像データ配列
		final String[] IMAGE_FILES = {"mahotsukai_01.png", "oji.png", "yumitsukai.png", "daitenshi.png"};
		Image[] charaImages = new Image[4];

		javax.swing.Timer timer;
		long startTime;                  // 計測開始時刻(ミリ秒)
		double clearTime = 0.0;          // クリア時の経過秒数

		public MyJPanel()
		{
			setPreferredSize(new Dimension(cols * SIZE, rows * SIZE + TIME_AREA_HEIGHT));
			setFocusable(true);
			addKeyListener(this);

			loadImages(); // ★ 起動時に画像を読み込む
			timer = new javax.swing.Timer(100, this); // 0.1秒ごとに画面を再描画
			// ※ キャラ選択後に開始するため、ここではまだ newMaze() を呼ばない
		}

		// ★ 画像ファイルを読み込むメソッド
		void loadImages()
{
    for (int i = 0; i < IMAGE_FILES.length; i++)
    {
        String path = "images/" + IMAGE_FILES[i];

        File file = new File(path);

        System.out.println("読み込み先: " + file.getAbsolutePath());

        if (file.exists())
        {
            ImageIcon icon = new ImageIcon(path);

            charaImages[i] = icon.getImage();

            System.out.println(
                IMAGE_FILES[i] + " 読み込み成功: "
                + icon.getIconWidth() + "x"
                + icon.getIconHeight()
            );
        }
        else
        {
            System.out.println("画像が見つかりません！");
        }
    }
}

		// 新しい迷路を作ってスタートに戻し、タイマーもリセットする
		void newMaze()
		{
			floor++;                         // 階層を1つ進める（初回は 0 -> 1）
			maze = MazeGenerator.generate(rows, cols);
			maze[rows - 2][cols - 2] = 2;    // ゴール
			px = 1;
			py = 1;
			clear = false;
			clearTime = 0.0;
			startTime = System.currentTimeMillis();
			timer.start();
		}

		public void paintComponent(Graphics g)
		{
			super.paintComponent(g);

			// ★ キャラクター選択画面の描画
			if (isSelecting)
			{
				drawSelectScreen(g);
				return;
			}

			// 迷路の描画
			for (int row = 0; row < rows; row++)
			{
				for (int col = 0; col < cols; col++)
				{
					if (maze[row][col] == 1)      g.setColor(Color.BLACK);
					else if (maze[row][col] == 2) g.setColor(Color.GREEN);
					else                          g.setColor(Color.WHITE);
					g.fillRect(col * SIZE, row * SIZE, SIZE, SIZE);
				}
			}

			// ★ 選んだ画像でプレイヤーを描画
			drawChara(g, selectedChara, px * SIZE + 2, py * SIZE + 2, SIZE - 4);

			// 下部ステータス欄の描画
			g.setColor(Color.LIGHT_GRAY);
			g.fillRect(0, rows * SIZE, cols * SIZE, TIME_AREA_HEIGHT);

			double displaySeconds = clear
				? clearTime
				: (System.currentTimeMillis() - startTime) / 1000.0;
			String timeText = String.format("Time: %.1f s", displaySeconds);

			g.setColor(Color.BLACK);
			g.setFont(new Font("SansSerif", Font.BOLD, 18));
			g.drawString(timeText, 12, rows * SIZE + 24);

			// 右側に現在の階層を表示
			String floorText = "Floor: " + floor + " F";
			g.drawString(floorText, cols * SIZE - 115, rows * SIZE + 24);

			// クリア表示
			if (clear)
			{
				g.setColor(Color.BLUE);
				g.setFont(new Font("Century", Font.BOLD, 48));
				g.drawString("CLEAR!  (R: next)", 40, rows * SIZE / 2);
			}
		}

		// ★ 迷路前のキャラクター選択画面を描画するメソッド
		void drawSelectScreen(Graphics g)
		{
			int w = getWidth();
			int h = getHeight();

			// 背景
			g.setColor(new Color(30, 35, 45));
			g.fillRect(0, 0, w, h);

			// タイトル・案内メッセージ
			g.setColor(Color.WHITE);
			g.setFont(new Font("SansSerif", Font.BOLD, 28));
			g.drawString("CHARACTER SELECT", w / 2 - 145, 110);

			g.setFont(new Font("SansSerif", Font.PLAIN, 18));
			g.drawString("数字キー [1] 〜 [4] を押してキャラを選んでください", w / 2 - 205, 160);

			// 4つのキャラクター枠を横に並べて表示
			int boxSize = 100;
			int gap = 25;
			int totalWidth = boxSize * 4 + gap * 3;
			int startX = (w - totalWidth) / 2;
			int startY = 230;

			for (int i = 0; i < 4; i++)
			{
				int bx = startX + i * (boxSize + gap);

				// カードの背景と白枠
				g.setColor(new Color(55, 65, 80));
				g.fillRoundRect(bx, startY, boxSize, boxSize + 40, 15, 15);
				g.setColor(Color.WHITE);
				g.drawRoundRect(bx, startY, boxSize, boxSize + 40, 15, 15);

				// プレビュー画像の描画
				drawChara(g, i + 1, bx + 15, startY + 15, boxSize - 30);

				// 下部に番号 [1]〜[4] を表示
				g.setColor(Color.YELLOW);
				g.setFont(new Font("SansSerif", Font.BOLD, 22));
				g.drawString("[" + (i + 1) + "]", bx + 36, startY + boxSize + 28);
			}
		}

		// ★ 指定された番号のキャラ画像（未設定時は代わりの色丸）を描画する共通メソッド
		void drawChara(Graphics g, int num, int x, int y, int size)
		{
			Image img = charaImages[num - 1];
			if (img != null)
			{
				g.drawImage(img, x, y, size, size, this);
			}
			else
			{
				// 画像ファイルが見つからない場合の予備表示（1:赤, 2:青, 3:橙, 4:紫）
				Color[] fallbackColors = {Color.RED, Color.CYAN, Color.ORANGE, Color.MAGENTA};
				g.setColor(fallbackColors[num - 1]);
				g.fillOval(x, y, size, size);
			}
		}

		public void actionPerformed(ActionEvent e)
		{
			repaint();
		}

		public void keyPressed(KeyEvent e)
		{
			int key = e.getKeyCode();

			// ★ キャラ選択画面中のキー操作（1〜4キーで決定して迷路開始）
			if (isSelecting)
			{
				if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_4)
				{
					selectedChara = key - KeyEvent.VK_0;
					isSelecting = false; // 選択画面を終了
					newMaze();           // 迷路生成＆タイマースタート
					repaint();
				}
				return;
			}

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
				if (maze[py][px] == 2)
				{
					clear = true;
					clearTime = (System.currentTimeMillis() - startTime) / 1000.0;
					timer.stop();
				}
				repaint();
			}
		}

		public void keyReleased(KeyEvent e){}
		public void keyTyped(KeyEvent e){}
	}
}


