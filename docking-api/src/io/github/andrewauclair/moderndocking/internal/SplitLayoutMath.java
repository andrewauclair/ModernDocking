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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The size calculations behind DockedSplitPanel. Nothing in here touches Swing, so the math can be tested on its own.
 * <p>
 * A split stores a weight for each of its panels. Weights are fractions of the space that is left after the dividers,
 * so pixel sizes are always worked out from the weights at layout time and never need fixing up afterward.
 */
public final class SplitLayoutMath {
	private static final double ROUNDING_TOLERANCE = 1e-9;

	private SplitLayoutMath() {
	}

	/**
	 * Share the available space between panels by weight, while keeping every panel at or above its minimum size.
	 * <p>
	 * A panel whose weighted share would be below its minimum is held at its minimum, and the panels that are left
	 * share the remaining space by weight. If the minimums don't fit at all, every panel shrinks in proportion to its minimum.
	 * <p>
	 * The returned sizes always add up to exactly the available space.
	 *
	 * @param available Space to share, in pixels
	 * @param weights Weight of each panel
	 * @param minimums Minimum size of each panel, in pixels
	 * @return Size of each panel, in pixels
	 */
	public static int[] distribute(int available, double[] weights, int[] minimums) {
		int count = weights.length;

		if (count == 0 || available <= 0) {
			return new int[count];
		}

		if (sum(minimums) >= available) {
			return shareByMinimums(available, minimums);
		}

		boolean[] heldAtMinimum = new boolean[count];
		double[] sizes = new double[count];

		// holding one panel at its minimum leaves less space for the others, which can push another panel below its
		// minimum. repeat until no new panel needs to be held. this runs at most once per panel.
		boolean anotherPanelHeld = true;

		while (anotherPanelHeld) {
			anotherPanelHeld = false;

			int heldSpace = 0;
			double freeWeight = 0;
			int freeCount = 0;

			for (int i = 0; i < count; i++) {
				if (heldAtMinimum[i]) {
					heldSpace += minimums[i];
				}
				else {
					freeWeight += weights[i];
					freeCount++;
				}
			}

			int freeSpace = available - heldSpace;

			for (int i = 0; i < count; i++) {
				if (heldAtMinimum[i]) {
					sizes[i] = minimums[i];
					continue;
				}

				sizes[i] = share(freeSpace, weights[i], freeWeight, freeCount);

				if (sizes[i] < minimums[i]) {
					heldAtMinimum[i] = true;
					anotherPanelHeld = true;
				}
			}
		}

		return roundKeepingTotal(sizes, available);
	}

	/**
	 * Work out the new size of the panel before a divider while the divider is dragged.
	 * <p>
	 * Only the two panels on either side of the divider change size, so their combined size stays the same. The result
	 * is clamped so that neither panel goes below its minimum size.
	 *
	 * @param firstSize Size of the panel before the divider when the drag started
	 * @param secondSize Size of the panel after the divider when the drag started
	 * @param firstMinimum Minimum size of the panel before the divider
	 * @param secondMinimum Minimum size of the panel after the divider
	 * @param distance Distance the divider has been dragged, negative toward the first panel
	 * @return New size of the panel before the divider
	 */
	public static int dragFirstSize(int firstSize, int secondSize, int firstMinimum, int secondMinimum, int distance) {
		int total = firstSize + secondSize;

		// the two panels are already smaller than their minimums allow, leave them alone
		if (firstMinimum + secondMinimum > total) {
			return firstSize;
		}

		int requested = firstSize + distance;
		int largest = total - secondMinimum;

		return Math.max(firstMinimum, Math.min(requested, largest));
	}

	private static double share(int space, double weight, double totalWeight, int panelCount) {
		// panels with no weight at all split the space evenly
		if (totalWeight <= 0) {
			return space / (double) panelCount;
		}
		return space * (weight / totalWeight);
	}

	private static int[] shareByMinimums(int available, int[] minimums) {
		double[] weights = new double[minimums.length];
		double[] sizes = new double[minimums.length];
		int totalMinimum = sum(minimums);

		for (int i = 0; i < minimums.length; i++) {
			weights[i] = minimums[i];
		}

		for (int i = 0; i < minimums.length; i++) {
			sizes[i] = share(available, weights[i], totalMinimum, minimums.length);
		}

		return roundKeepingTotal(sizes, available);
	}

	/**
	 * Round sizes down to whole pixels, then hand the leftover pixels one at a time to the sizes that lost the most
	 * when they were rounded. This keeps the total exact without making any panel jump by more than a pixel.
	 */
	private static int[] roundKeepingTotal(double[] sizes, int total) {
		int[] rounded = new int[sizes.length];
		int used = 0;

		for (int i = 0; i < sizes.length; i++) {
			// the tiny nudge stops values like 49.99999999 from losing a whole pixel to floating point error
			rounded[i] = (int) Math.floor(sizes[i] + ROUNDING_TOLERANCE);
			used += rounded[i];
		}

		List<Integer> mostRoundedDown = new ArrayList<>();

		for (int i = 0; i < sizes.length; i++) {
			mostRoundedDown.add(i);
		}

		// stable sort, so ties go to the earlier panel and the result never flickers between layouts
		mostRoundedDown.sort(Comparator.comparingDouble((Integer i) -> sizes[i] - rounded[i]).reversed());

		int leftover = total - used;

		for (int i = 0; leftover > 0; i = (i + 1) % sizes.length) {
			rounded[mostRoundedDown.get(i)]++;
			leftover--;
		}

		return rounded;
	}

	private static int sum(int[] values) {
		int total = 0;

		for (int value : values) {
			total += value;
		}
		return total;
	}
}
