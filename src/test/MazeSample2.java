package src.test;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;


public class MazeSample2 extends JFrame
{
	public MazeSample2()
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
		SwingUtilities.invokeLater(() -> new MazeSample2());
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
		final int TIME_AREA_HEIGHT = 35; // 下部タイマー欄の高さ(px)
		boolean clear = false;

		javax.swing.Timer timer;
		long startTime;                  // 計測開始時刻(ミリ秒)
		double clearTime = 0.0;          // クリア時の経過秒数

		int floor =0;

		public MyJPanel()
        {
            setPreferredSize(new Dimension(
            cols * SIZE,
            rows * SIZE + TIME_AREA_HEIGHT));

            setFocusable(true);
            addKeyListener(this);

            timer = new javax.swing.Timer(100, this);

            newMaze();

			
        }
		// 新しい迷路を作ってスタートに戻す
		void newMaze()
		{
			floor ++;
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

			// プレイヤー
			g.setColor(Color.RED);
			g.fillOval(px * SIZE + 4, py * SIZE + 4, SIZE - 8, SIZE - 8);

			// 下部タイマー欄の描画
			g.setColor(Color.LIGHT_GRAY);
			g.fillRect(0, rows * SIZE, cols * SIZE, TIME_AREA_HEIGHT);

			double displaySeconds = clear
				? clearTime
				: (System.currentTimeMillis() - startTime) / 1000.0;
			String timeText = String.format("Time: %.1f s", displaySeconds);

			g.setColor(Color.BLACK);
			g.setFont(new Font("SansSerif", Font.BOLD, 20));
			g.drawString(timeText, 12, rows * SIZE + 25);

			// 右側に現在の階層（何回目か）を表示
			String floorText = "Floor: " + floor + " F";
			g.drawString(floorText, cols * SIZE - 130, rows * SIZE + 25);

			// クリア表示
			if (clear)
			{
				g.setColor(Color.BLUE);
				g.setFont(new Font("Century", Font.BOLD, 48));
				g.drawString("CLEAR!  (R: next)", 40, rows * SIZE / 2);
			}

			
		}

		public void keyPressed(KeyEvent e)
		{
			int key = e.getKeyCode();

			// ★ クリア済みのときだけ Rキーで次の迷路＆タイマーリセット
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
				if (maze[py][px] == 2) clear = true;
				repaint();
			}
		}

		public void keyReleased(KeyEvent e){}
		public void keyTyped(KeyEvent e){}
		public void actionPerformed(java.awt.event.ActionEvent e) 
		{
			repaint();
		}
	}
}