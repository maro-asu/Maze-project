package src.test;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class MazeSample7 extends JFrame
{
	public MazeSample7()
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
		SwingUtilities.invokeLater(() -> new MazeSample7());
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
		boolean facingRight = true;      // プレイヤーの向き（true: 右向き, false: 左向き）
		boolean clear = false;

		int floor = 0;                   // 現在の階層（newMazeで1になる）
		int selectedChara = 1;           // 選んだキャラ番号（1〜4）
		boolean isSelecting = true;      // 起動時はキャラ選択画面からスタート

		// 4種類の画像ファイル名と、元画像・左右反転画像の配列
		final String[] IMAGE_FILES = {"mahotsukai_01.png", "oji.png", "yumitsukai.png", "daitenshi.png"};
		Image[] charaImages = new Image[4];
		Image[] flippedCharaImages = new Image[4];

		javax.swing.Timer timer;
		long startTime;                  // 計測開始時刻(ミリ秒)
		double clearTime = 0.0;          // クリア時の経過秒数

		public MyJPanel()
		{
			setPreferredSize(new Dimension(cols * SIZE, rows * SIZE + TIME_AREA_HEIGHT));
			setFocusable(true);
			addKeyListener(this);

			loadImages(); // 起動時に画像を読み込み、左右反転画像も生成する
			timer = new javax.swing.Timer(100, this); // 0.1秒ごとに画面を再描画
		}

		// 画像ファイルを読み込み、PixelGrabber + MemoryImageSource で左右反転画像を作る
		void loadImages()
{
    MediaTracker tracker = new MediaTracker(this);

    for (int i = 0; i < IMAGE_FILES.length; i++)
    {
        String path = "images/" + IMAGE_FILES[i];

        File file = new File(path);

        if (file.exists())
        {
            Image img = new ImageIcon(path).getImage();

            charaImages[i] = img;
            tracker.addImage(img, i);

            System.out.println("画像読み込み成功: " + path);
        }
        else
        {
            System.out.println("画像が見つかりません: " + path);
        }
    }

    try
    {
        tracker.waitForAll();
    }
    catch (InterruptedException e)
    {
        System.out.println("画像読み込みエラー");
        Thread.currentThread().interrupt();
    }

    // 左右反転画像の生成
    for (int i = 0; i < charaImages.length; i++)
    {
        Image img = charaImages[i];

        if (img == null) continue;

        int width = img.getWidth(this);
        int height = img.getHeight(this);

        if (width <= 0 || height <= 0) continue;

        int[] motodata = new int[width * height];
        int[] newdata = new int[width * height];

        PixelGrabber pg = new PixelGrabber(
            img, 0, 0, width, height, motodata, 0, width
        );

        try
        {
            pg.grabPixels();
        }
        catch (InterruptedException e)
        {
            System.out.println("反転画像生成エラー");
            Thread.currentThread().interrupt();
            continue;
        }

        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                newdata[y * width + x] =
                    motodata[y * width + (width - x - 1)];
            }
        }

        flippedCharaImages[i] =
            createImage(new MemoryImageSource(
                width, height, newdata, 0, width
            ));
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
			facingRight = true;              // 新しい階層では右向きにリセット
			clear = false;
			clearTime = 0.0;
			startTime = System.currentTimeMillis();
			timer.start();
		}

		public void paintComponent(Graphics g)
		{
			super.paintComponent(g);

			// キャラクター選択画面の描画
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

			// 現在の向き（facingRight）を反映してプレイヤーを描画
			drawChara(g, selectedChara, px * SIZE + 2, py * SIZE + 2, SIZE - 4, facingRight);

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

		// 迷路前のキャラクター選択画面を描画するメソッド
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

				// プレビュー画像の描画（選択画面は右向き表示）
				drawChara(g, i + 1, bx + 15, startY + 15, boxSize - 30, true);

				// 下部に番号 [1]〜[4] を表示
				g.setColor(Color.YELLOW);
				g.setFont(new Font("SansSerif", Font.BOLD, 22));
				g.drawString("[" + (i + 1) + "]", bx + 36, startY + boxSize + 28);
			}
		}

		// 指定された番号のキャラ画像を向きに合わせて描画する共通メソッド
		void drawChara(Graphics g, int num, int x, int y, int size, boolean right)
		{
			Image img = right ? charaImages[num - 1] : flippedCharaImages[num - 1];
			if (img == null)
			{
				img = charaImages[num - 1];
			}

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

			// キャラ選択画面中のキー操作（1〜4キーで決定して迷路開始）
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
				case KeyEvent.VK_LEFT:  nx--; facingRight = true; break; // 左向き
				case KeyEvent.VK_RIGHT: nx++; facingRight = false;  break; // 右向き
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
			else
			{
				repaint();
			}
		}

		public void keyReleased(KeyEvent e){}
		public void keyTyped(KeyEvent e){}
	}
}

