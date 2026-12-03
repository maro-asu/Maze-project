package src.test;

import java.util.*;

public class MazeGenerator
{
	private static final Random rand = new Random();

	// rows, cols は奇数を渡す。0=通路, 1=壁
	public static int[][] generate(int rows, int cols)
{
	int[][] m = new int[rows][cols];
	for (int[] row : m) Arrays.fill(row, 1);

	int[][] dirs = {{0, -2}, {0, 2}, {-2, 0}, {2, 0}};
	List<int[]> cells = new ArrayList<>();      // 掘った場所のリスト

	m[1][1] = 0;
	cells.add(new int[]{1, 1});

	while (!cells.isEmpty())
	{
		// 掘った場所からランダムに1つ選ぶ
		int idx = rand.nextInt(cells.size());
		int[] cur = cells.get(idx);
		int cx = cur[0], cy = cur[1];

		List<int[]> list = new ArrayList<>(Arrays.asList(dirs));
		Collections.shuffle(list, rand);

		boolean dug = false;
		for (int[] d : list)
		{
			int nx = cx + d[0];
			int ny = cy + d[1];
			if (nx > 0 && nx < cols - 1 && ny > 0 && ny < rows - 1 && m[ny][nx] == 1)
			{
				m[cy + d[1] / 2][cx + d[0] / 2] = 0;
				m[ny][nx] = 0;
				cells.add(new int[]{nx, ny});
				dug = true;
				break;
			}
		}

		if (!dug) cells.remove(idx);            // 掘れない場所はリストから外す
	}
	return m;
}
}
