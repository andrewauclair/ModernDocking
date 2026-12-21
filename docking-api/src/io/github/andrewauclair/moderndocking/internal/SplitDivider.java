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

import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;

/**
 * The bar between two panels of a DockedSplitPanel. Dragging it resizes the two panels on either side and nothing else.
 */
public class SplitDivider extends JComponent {
	/**
	 * The split this divider belongs to
	 */
	private final DockedSplitPanel split;

	/**
	 * Mouse position along the split when the drag started, in screen coordinates
	 */
	private int dragStartPosition;

	/**
	 * Size of the panel before this divider when the drag started
	 */
	private int firstSizeAtDragStart;

	/**
	 * Size of the panel after this divider when the drag started
	 */
	private int secondSizeAtDragStart;

	/**
	 * Create a new divider for a split
	 *
	 * @param split The split this divider belongs to
	 */
	public SplitDivider(DockedSplitPanel split) {
		this.split = split;

		if (split.isHorizontal()) {
			setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
		}
		else {
			setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));
		}

		MouseAdapter mouseHandler = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				startDrag(e);
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				drag(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				split.dividerDragFinished();
			}

			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() >= 2) {
					split.evenOutDivider(dividerIndex());
				}
			}
		};

		addMouseListener(mouseHandler);
		addMouseMotionListener(mouseHandler);
	}

	private void startDrag(MouseEvent e) {
		int index = dividerIndex();

		if (index == -1) {
			return;
		}

		dragStartPosition = positionAlongSplit(e);
		firstSizeAtDragStart = split.childSize(index);
		secondSizeAtDragStart = split.childSize(index + 1);
	}

	private void drag(MouseEvent e) {
		int distance = positionAlongSplit(e) - dragStartPosition;

		split.dragDivider(dividerIndex(), firstSizeAtDragStart, secondSizeAtDragStart, distance);
	}

	/**
	 * Position of the mouse along the split. Uses screen coordinates because the divider itself moves while it's dragged.
	 */
	private int positionAlongSplit(MouseEvent e) {
		if (split.isHorizontal()) {
			return e.getXOnScreen();
		}
		return e.getYOnScreen();
	}

	/**
	 * This divider sits between the children at dividerIndex() and dividerIndex() + 1
	 */
	private int dividerIndex() {
		return split.indexOfDivider(this);
	}
}
