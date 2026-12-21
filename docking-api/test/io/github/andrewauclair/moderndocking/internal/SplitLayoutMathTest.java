/*
Copyright (c) 2026 Andrew Auclair

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NON-INFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
 */
package io.github.andrewauclair.moderndocking.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SplitLayoutMathTest {
	@Test
	void sharesSpaceByWeight() {
		int[] sizes = SplitLayoutMath.distribute(600, new double[] { 0.5, 0.25, 0.25 }, new int[] { 0, 0, 0 });

		assertArrayEquals(new int[] { 300, 150, 150 }, sizes);
	}

	@Test
	void weightsDoNotNeedToAddUpToOne() {
		int[] sizes = SplitLayoutMath.distribute(600, new double[] { 2, 1, 1 }, new int[] { 0, 0, 0 });

		assertArrayEquals(new int[] { 300, 150, 150 }, sizes);
	}

	@Test
	void sizesAlwaysAddUpToTheAvailableSpace() {
		int[] sizes = SplitLayoutMath.distribute(100, new double[] { 1, 1, 1 }, new int[] { 0, 0, 0 });

		assertEquals(100, sizes[0] + sizes[1] + sizes[2]);
		assertTrue(sizes[0] >= 33 && sizes[0] <= 34);
	}

	@Test
	void panelBelowItsMinimumIsHeldAtItsMinimum() {
		// the second panel would get 50, but needs 120. the others share the rest by weight.
		int[] sizes = SplitLayoutMath.distribute(500, new double[] { 0.45, 0.1, 0.45 }, new int[] { 0, 120, 0 });

		assertArrayEquals(new int[] { 190, 120, 190 }, sizes);
	}

	@Test
	void holdingOnePanelCanPushAnotherBelowItsMinimum() {
		// holding the first panel at 200 leaves 100 for the other two, which pushes the second below its 80
		int[] sizes = SplitLayoutMath.distribute(300, new double[] { 0.2, 0.4, 0.4 }, new int[] { 200, 80, 0 });

		assertArrayEquals(new int[] { 200, 80, 20 }, sizes);
	}

	@Test
	void minimumsThatDoNotFitShrinkInProportion() {
		int[] sizes = SplitLayoutMath.distribute(150, new double[] { 0.5, 0.5 }, new int[] { 100, 200 });

		assertArrayEquals(new int[] { 50, 100 }, sizes);
	}

	@Test
	void panelsWithNoWeightShareEvenly() {
		int[] sizes = SplitLayoutMath.distribute(300, new double[] { 0, 0, 0 }, new int[] { 0, 0, 0 });

		assertArrayEquals(new int[] { 100, 100, 100 }, sizes);
	}

	@Test
	void noSpaceMeansNoSize() {
		assertArrayEquals(new int[] { 0, 0 }, SplitLayoutMath.distribute(0, new double[] { 1, 1 }, new int[] { 10, 10 }));
		assertArrayEquals(new int[0], SplitLayoutMath.distribute(100, new double[0], new int[0]));
	}

	@Test
	void randomLayoutsKeepTheirTotalAndMinimums() {
		Random random = new Random(1234);

		for (int run = 0; run < 2000; run++) {
			int count = 1 + random.nextInt(6);
			double[] weights = new double[count];
			int[] minimums = new int[count];
			int totalMinimum = 0;

			for (int i = 0; i < count; i++) {
				weights[i] = random.nextDouble();
				minimums[i] = random.nextInt(80);
				totalMinimum += minimums[i];
			}

			int available = random.nextInt(800);
			int[] sizes = SplitLayoutMath.distribute(available, weights, minimums);

			int total = 0;

			for (int i = 0; i < count; i++) {
				total += sizes[i];

				if (totalMinimum < available) {
					assertTrue(sizes[i] >= minimums[i], "run " + run + ": panel " + i + " is below its minimum");
				}
			}

			assertEquals(available, total, "run " + run + ": sizes don't add up");
		}
	}

	@Test
	void draggingMovesTheDividerByTheDistance() {
		assertEquals(230, SplitLayoutMath.dragFirstSize(200, 300, 50, 50, 30));
		assertEquals(170, SplitLayoutMath.dragFirstSize(200, 300, 50, 50, -30));
	}

	@Test
	void draggingStopsAtTheFirstPanelsMinimum() {
		assertEquals(150, SplitLayoutMath.dragFirstSize(200, 300, 150, 50, -100));
	}

	@Test
	void draggingStopsAtTheSecondPanelsMinimum() {
		assertEquals(400, SplitLayoutMath.dragFirstSize(200, 300, 50, 100, 500));
	}

	@Test
	void draggingPanelsThatAreAlreadyTooSmallDoesNothing() {
		assertEquals(100, SplitLayoutMath.dragFirstSize(100, 100, 150, 150, 40));
	}
}
