/*
Copyright (c) 2022-2026 Andrew Auclair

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

import io.github.andrewauclair.moderndocking.Dockable;
import io.github.andrewauclair.moderndocking.DockingRegion;
import io.github.andrewauclair.moderndocking.api.DockingAPI;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.swing.JSplitPane;
import javax.swing.UIManager;

/**
 * DockingPanel that lays out any number of panels side by side (horizontal) or stacked (vertical), with a divider
 * between each pair.
 * <p>
 * Splits stay flat: docking beside a panel that is already in a split running the same direction adds a sibling to
 * that split instead of nesting a new one. Each panel has a weight, its share of the space left after the dividers.
 * Sizes are worked out from the weights every time the split is laid out, so a split looks right as soon as it has a
 * size and never needs adjusting after it's on screen.
 * <p>
 * Changes only ever touch the panels involved. Dragging a divider resizes the two panels beside it. Docking a panel
 * takes its space from the panel it was docked beside, and undocking gives the space back to that panel.
 */
public class DockedSplitPanel extends DockingPanel {
	/**
	 * Divider size to use when the look and feel doesn't provide one
	 */
	private static final int DEFAULT_DIVIDER_SIZE = 5;

	/**
	 * The docking instance this panel belongs to
	 */
	private final DockingAPI docking;

	/**
	 * The window this panel is in. Used to tell new dockables which window they are part of
	 */
	private final Window window;

	/**
	 * JSplitPane.HORIZONTAL_SPLIT (panels side by side) or JSplitPane.VERTICAL_SPLIT (panels stacked)
	 */
	private final int orientation;

	/**
	 * The anchor this panel belongs to, if any
	 */
	private String anchor;

	/**
	 * The parent panel of this split panel
	 */
	private DockingPanel dockedParent;

	/**
	 * Panels in this split, left to right or top to bottom
	 */
	private final List<DockingPanel> children = new ArrayList<>();

	/**
	 * Weight of each panel in children, at the same index
	 */
	private final List<Double> weights = new ArrayList<>();

	/**
	 * Dividers between the panels. dividers.get(i) sits between children.get(i) and children.get(i + 1)
	 */
	private final List<SplitDivider> dividers = new ArrayList<>();

	/**
	 * The panel each docked panel took its space from, so undocking can give the space back to the same panel
	 */
	private final Map<DockingPanel, DockingPanel> spaceTakenFrom = new HashMap<>();

	/**
	 * The panels and weights of the last layout, and the pixel sizes it gave them. Null until the split is first laid out.
	 */
	private LastLayout lastLayout = null;

	/**
	 * The divider drag in progress, if any
	 */
	private DividerDrag activeDrag = null;

	/**
	 * Create a new, empty DockedSplitPanel
	 *
	 * @param docking The docking instance
	 * @param window The window this panel is in. Used to tell the child DockableWrappers what Window they are a part of
	 * @param anchor The anchor associated with this docking panel
	 * @param orientation JSplitPane.HORIZONTAL_SPLIT or JSplitPane.VERTICAL_SPLIT
	 */
	public DockedSplitPanel(DockingAPI docking, Window window, String anchor, int orientation) {
		this.docking = docking;
		this.window = window;
		this.anchor = anchor;
		this.orientation = orientation;

		setLayout(new SplitLayout());
	}

	/**
	 * Dock a new panel beside a docked panel.
	 * <p>
	 * When the target is already in a split running the same direction, the new panel joins that split. Otherwise the
	 * target is replaced with a new split holding the target and the new panel.
	 *
	 * @param docking The docking instance
	 * @param window The window the target is in
	 * @param anchor The anchor of the target
	 * @param parent The parent of the target
	 * @param target The panel to dock beside
	 * @param newPanel The panel being docked
	 * @param region Side of the target to dock on. Must not be CENTER
	 * @param proportion Share of the target's space to give to the new panel
	 */
	public static void dockBeside(DockingAPI docking, Window window, String anchor, DockingPanel parent, DockingPanel target,
								  DockingPanel newPanel, DockingRegion region, double proportion) {
		int orientation = orientationFor(region);
		boolean after = isAfter(region);

		if (parent instanceof DockedSplitPanel) {
			DockedSplitPanel parentSplit = (DockedSplitPanel) parent;

			if (parentSplit.orientation == orientation) {
				parentSplit.insertBeside(target, newPanel, after, proportion);
				return;
			}
		}

		DockedSplitPanel split = new DockedSplitPanel(docking, window, anchor, orientation);

		parent.replaceChild(target, split);

		split.addChild(target, 1.0);
		split.insertBeside(target, newPanel, after, proportion);
	}

	/**
	 * The split orientation that docking to a region creates
	 *
	 * @param region The region being docked to
	 * @return JSplitPane.HORIZONTAL_SPLIT for EAST and WEST, otherwise JSplitPane.VERTICAL_SPLIT
	 */
	public static int orientationFor(DockingRegion region) {
		if (region == DockingRegion.EAST || region == DockingRegion.WEST) {
			return JSplitPane.HORIZONTAL_SPLIT;
		}
		return JSplitPane.VERTICAL_SPLIT;
	}

	/**
	 * Check if docking to a region places the new panel after (right of or below) the target
	 */
	private static boolean isAfter(DockingRegion region) {
		return region == DockingRegion.EAST || region == DockingRegion.SOUTH;
	}

	/**
	 * Get the orientation of this split
	 *
	 * @return JSplitPane.HORIZONTAL_SPLIT or JSplitPane.VERTICAL_SPLIT
	 */
	public int getOrientation() {
		return orientation;
	}

	/**
	 * Check if the panels in this split are side by side
	 *
	 * @return True if this split is horizontal
	 */
	public boolean isHorizontal() {
		return orientation == JSplitPane.HORIZONTAL_SPLIT;
	}

	@Override
	public List<DockingPanel> getChildren() {
		return Collections.unmodifiableList(new ArrayList<>(children));
	}

	/**
	 * Get the weight of each panel, in the same order as getChildren()
	 *
	 * @return The weights of the panels
	 */
	public List<Double> getWeights() {
		return Collections.unmodifiableList(new ArrayList<>(weights));
	}

	/**
	 * Add a panel to the end of this split. Used when restoring layouts, where the weights are already known.
	 *
	 * @param panel The panel to add
	 * @param weight The weight of the panel
	 */
	public void addChild(DockingPanel panel, double weight) {
		children.add(panel);
		weights.add(weight);

		attach(panel);
		layoutChanged();
	}

	/**
	 * Insert a panel next to one already in this split. The new panel takes its space from the existing panel, so no
	 * other panel changes size.
	 *
	 * @param target The panel to insert beside
	 * @param panel The panel to insert
	 * @param after True to insert after (right of or below) the target, false to insert before it
	 * @param proportion Share of the target's space to give to the new panel
	 */
	public void insertBeside(DockingPanel target, DockingPanel panel, boolean after, double proportion) {
		int targetIndex = children.indexOf(target);

		if (targetIndex == -1) {
			return;
		}

		// the new divider takes up space too. take it from the target so the other panels don't move
		double dividerSpace = 0;

		if (useCurrentSizesAsWeights()) {
			dividerSpace = dividerSize();
		}

		double space = Math.max(0, weights.get(targetIndex) - dividerSpace);
		double newWeight = space * clampProportion(proportion);

		weights.set(targetIndex, space - newWeight);

		int newIndex = targetIndex;

		if (after) {
			newIndex = targetIndex + 1;
		}

		children.add(newIndex, panel);
		weights.add(newIndex, newWeight);
		spaceTakenFrom.put(panel, target);

		attach(panel);
		layoutChanged();
	}

	/**
	 * Insert a panel at the start or end of this split. The new panel takes its space evenly from every panel.
	 *
	 * @param panel The panel to insert
	 * @param atEnd True to insert at the end (right or bottom), false to insert at the start
	 * @param proportion Share of the whole split to give to the new panel
	 */
	private void insertAtEdge(DockingPanel panel, boolean atEnd, double proportion) {
		double share = clampProportion(proportion);
		double total = totalWeight();

		for (int i = 0; i < weights.size(); i++) {
			weights.set(i, weights.get(i) * (1.0 - share));
		}

		double newWeight = total * share;

		if (atEnd) {
			children.add(panel);
			weights.add(newWeight);
		}
		else {
			children.add(0, panel);
			weights.add(0, newWeight);
		}

		attach(panel);
		layoutChanged();
	}

	@Override
	public void dock(Dockable dockable, DockingRegion region, double dividerProportion) {
		DockableWrapper wrapper = DockingInternal.get(docking).getWrapper(dockable);
		wrapper.setWindow(window);

		// a split has no center to dock into, so docking to its center docks to its start instead
		if (region == DockingRegion.CENTER) {
			if (isHorizontal()) {
				region = DockingRegion.WEST;
			}
			else {
				region = DockingRegion.NORTH;
			}
		}

		DockingPanel newPanel = DockingPanels.createPanel(docking, wrapper, anchor);

		if (orientationFor(region) == orientation) {
			insertAtEdge(newPanel, isAfter(region), dividerProportion);
		}
		else {
			dockBeside(docking, window, anchor, dockedParent, this, newPanel, region, dividerProportion);
		}
	}

	@Override
	public void undock(Dockable dockable) {
		// dockables are never docked directly in a split, they're always inside one of its children
	}

	@Override
	public void replaceChild(DockingPanel child, DockingPanel newChild) {
		int index = children.indexOf(child);

		if (index == -1) {
			return;
		}

		remove(child);

		// a split running the same direction as this one would be nested for no reason, take its panels instead
		if (newChild instanceof DockedSplitPanel && ((DockedSplitPanel) newChild).orientation == orientation) {
			absorbSplit(index, (DockedSplitPanel) newChild);
		}
		else {
			children.set(index, newChild);
			attach(newChild);
			replaceInSpaceTaken(child, newChild);
		}

		layoutChanged();
	}

	/**
	 * Keep track of where space was taken from when a panel is swapped for another, for example when a simple panel
	 * becomes a tabbed panel
	 */
	private void replaceInSpaceTaken(DockingPanel oldPanel, DockingPanel newPanel) {
		DockingPanel takenFrom = spaceTakenFrom.remove(oldPanel);

		if (takenFrom != null) {
			spaceTakenFrom.put(newPanel, takenFrom);
		}

		spaceTakenFrom.replaceAll((panel, from) -> {
			if (from == oldPanel) {
				return newPanel;
			}
			return from;
		});
	}

	/**
	 * Replace the panel at index with the panels of another split that runs the same direction. The nested panels
	 * share the space of the panel they replace by their own weights.
	 */
	private void absorbSplit(int index, DockedSplitPanel nested) {
		boolean inPixels = useCurrentSizesAsWeights();
		List<Double> spaces = nested.shareSpace(weights.get(index), inPixels, dividerSize());

		children.remove(index);
		weights.remove(index);

		for (int i = 0; i < nested.children.size(); i++) {
			DockingPanel panel = nested.children.get(i);

			children.add(index + i, panel);
			weights.add(index + i, spaces.get(i));

			attach(panel);
		}

		spaceTakenFrom.putAll(nested.spaceTakenFrom);
		nested.clear();
	}

	/**
	 * Split the space this split covers in its parent between its panels, for when the parent takes the panels over
	 *
	 * @param space The space this split covers, as a weight of the parent
	 * @param inPixels True if the parent's weights are pixel sizes
	 * @param dividerSize Size of a divider, in pixels
	 * @return The space for each panel, as weights of the parent
	 */
	private List<Double> shareSpace(double space, boolean inPixels, int dividerSize) {
		List<Double> spaces = new ArrayList<>();

		if (inPixels) {
			// the dividers move into the parent with the panels, so the panels keep exactly the sizes they had on screen
			if (lastLayout != null && lastLayout.matches(children, weights)) {
				for (int size : lastLayout.sizes) {
					spaces.add((double) size);
				}
				return spaces;
			}

			space = Math.max(0, space - dividerSize * dividers.size());
		}

		double total = totalWeight();

		for (double weight : weights) {
			if (total > 0) {
				spaces.add(space * weight / total);
			}
			else {
				spaces.add(space / weights.size());
			}
		}
		return spaces;
	}

	@Override
	public void removeChild(DockingPanel child) {
		int index = children.indexOf(child);

		if (index == -1) {
			return;
		}

		// the divider beside the removed panel goes too. give its space to the same panel so the others don't move
		double dividerSpace = 0;

		if (useCurrentSizesAsWeights() && children.size() > 1) {
			dividerSpace = dividerSize();
		}

		double space = weights.get(index) + dividerSpace;

		children.remove(index);
		weights.remove(index);
		remove(child);

		DockingPanel receiver = panelToReceiveSpace(index, spaceTakenFrom.remove(child));

		if (receiver != null) {
			int receiverIndex = children.indexOf(receiver);
			weights.set(receiverIndex, weights.get(receiverIndex) + space);
		}

		layoutChanged();
		collapseIfNeeded();
	}

	/**
	 * Pick the panel that gets the space of a removed panel. Prefer the panel it originally took its space from, as
	 * long as that panel is still right beside it. Otherwise, use the panel before it, or the panel after it if it was first.
	 *
	 * @param removedIndex Index the removed panel had
	 * @param takenFrom The panel the removed panel took its space from, if any
	 * @return The panel to receive the space, or null if no panels are left
	 */
	private DockingPanel panelToReceiveSpace(int removedIndex, DockingPanel takenFrom) {
		if (children.isEmpty()) {
			return null;
		}

		int before = removedIndex - 1;
		int after = removedIndex;

		if (takenFrom != null && children.contains(takenFrom)) {
			int takenFromIndex = children.indexOf(takenFrom);

			if (takenFromIndex == before || takenFromIndex == after) {
				return takenFrom;
			}
		}

		if (before >= 0) {
			return children.get(before);
		}
		return children.get(after);
	}

	/**
	 * A split with one panel left is replaced by that panel, and an empty split is removed
	 */
	private void collapseIfNeeded() {
		// safety against partially configured layout restorations
		if (dockedParent == null) {
			return;
		}

		if (children.size() == 1) {
			DockingPanel onlyChild = children.get(0);

			clear();
			dockedParent.replaceChild(this, onlyChild);
		}
		else if (children.isEmpty()) {
			dockedParent.removeChild(this);
		}
	}

	/**
	 * Start dragging a divider. Remembers the sizes of everything the drag can change, so every step of the drag starts
	 * from the same place and dragging back puts everything back exactly.
	 *
	 * @param index Index of the divider
	 */
	public void startDividerDrag(int index) {
		if (!isDividerIndex(index)) {
			return;
		}

		activeDrag = new DividerDrag(index, childSize(index), childSize(index + 1));
		activeDrag.saveSplitSizes(children.get(index));
		activeDrag.saveSplitSizes(children.get(index + 1));
	}

	/**
	 * Move the divider being dragged. Only the panels touching the divider change size: the two panels beside it, and
	 * inside them, only the nested panels along the edge that moved.
	 *
	 * @param distance Distance dragged since the drag started, negative toward the start of the split
	 */
	public void dragDivider(int distance) {
		if (activeDrag == null || !isDividerIndex(activeDrag.index)) {
			return;
		}

		activeDrag.restoreSplitSizes();

		int index = activeDrag.index;
		DockingPanel first = children.get(index);
		DockingPanel second = children.get(index + 1);

		int firstMinimum = sizeAlongSplit(first.getMinimumSize());
		int secondMinimum = sizeAlongSplit(second.getMinimumSize());

		int firstSize = SplitLayoutMath.dragFirstSize(activeDrag.firstSize, activeDrag.secondSize, firstMinimum, secondMinimum, distance);
		int change = firstSize - activeDrag.firstSize;

		// the divider is the end edge of the first panel and the start edge of the second
		edgeMoved(first, orientation, true, change, activeDrag);
		edgeMoved(second, orientation, false, -change, activeDrag);

		sharePairSpace(index, firstSize, activeDrag.firstSize + activeDrag.secondSize);
	}

	/**
	 * Finish dragging a divider
	 */
	public void finishDividerDrag() {
		activeDrag = null;
		docking.getAppState().persist();
	}

	/**
	 * Give the two panels beside a divider the same size
	 *
	 * @param index Index of the divider
	 */
	public void evenOutDivider(int index) {
		if (!isDividerIndex(index)) {
			return;
		}

		int firstSize = childSize(index);
		int evenSize = (firstSize + childSize(index + 1)) / 2;

		startDividerDrag(index);
		dragDivider(evenSize - firstSize);
		finishDividerDrag();
	}

	/**
	 * A panel beside a dragged divider changed size because one of its edges moved. If the panel is a split, only the
	 * panels inside it that touch that edge change size, all the way down. Everything else keeps its size.
	 *
	 * @param panel The panel that changed size
	 * @param edgeOrientation Orientation of the split whose divider moved
	 * @param atEnd True if the end edge (right or bottom) of the panel moved, false for its start edge (left or top)
	 * @param change How much the panel grew, negative if it shrank
	 * @param drag The drag in progress
	 */
	private static void edgeMoved(DockingPanel panel, int edgeOrientation, boolean atEnd, int change, DividerDrag drag) {
		if (!(panel instanceof DockedSplitPanel)) {
			return;
		}

		DockedSplitPanel split = (DockedSplitPanel) panel;

		// a split that hadn't been laid out when the drag started has no sizes to keep, it resizes evenly instead
		if (!drag.hasSavedSizes(split)) {
			return;
		}

		if (split.orientation == edgeOrientation) {
			// the split runs the same direction as the drag, so only its first or last panel touches the moving edge
			int edgeIndex = 0;

			if (atEnd) {
				edgeIndex = split.children.size() - 1;
			}

			// the weights are pixel sizes during a drag, so growing the panel at the edge by the change keeps the rest as they are
			split.weights.set(edgeIndex, Math.max(0, split.weights.get(edgeIndex) + change));
			split.layoutChanged();

			edgeMoved(split.children.get(edgeIndex), edgeOrientation, atEnd, change, drag);
		}
		else {
			// the split runs across the drag, so the moving edge touches every panel in it
			for (DockingPanel child : split.children) {
				edgeMoved(child, edgeOrientation, atEnd, change, drag);
			}
		}
	}

	/**
	 * Split the space of the two panels beside a divider so that the first one gets firstSize pixels
	 */
	private void sharePairSpace(int index, int firstSize, int pairSize) {
		if (pairSize <= 0) {
			return;
		}

		double pairWeight = weights.get(index) + weights.get(index + 1);
		double firstWeight = pairWeight * firstSize / pairSize;

		weights.set(index, firstWeight);
		weights.set(index + 1, pairWeight - firstWeight);

		layoutChanged();
	}

	/**
	 * Get the size of a panel along the split, its width in a horizontal split and its height in a vertical split
	 *
	 * @param index Index of the panel
	 * @return Size of the panel, in pixels
	 */
	public int childSize(int index) {
		return sizeAlongSplit(children.get(index).getSize());
	}

	/**
	 * Check that an index is a divider with a panel on both sides. A divider can be removed while it's being dragged
	 * if a dockable is undocked at the same time.
	 */
	private boolean isDividerIndex(int index) {
		return index >= 0 && index + 1 < children.size();
	}

	/**
	 * Find the index of a divider in this split
	 *
	 * @param divider The divider to find
	 * @return Index of the divider, or -1 if it's not in this split
	 */
	public int indexOfDivider(SplitDivider divider) {
		return dividers.indexOf(divider);
	}

	@Override
	public String getAnchor() {
		return anchor;
	}

	@Override
	public void setAnchor(String anchor) {
		this.anchor = anchor;
	}

	@Override
	public void setParent(DockingPanel parent) {
		this.dockedParent = parent;
	}

	/**
	 * Make a panel a child of this split, both as a docking panel and as a Swing component
	 */
	private void attach(DockingPanel panel) {
		panel.setParent(this);
		add(panel);
	}

	/**
	 * Remove all panels and dividers. Used when this split is being replaced and its panels are moving elsewhere.
	 */
	private void clear() {
		children.clear();
		weights.clear();
		spaceTakenFrom.clear();
		removeAll();
		dividers.clear();
	}

	/**
	 * Called after any change to the panels or weights. Keeps one divider between each pair of panels and lays the split out again.
	 */
	private void layoutChanged() {
		int dividersNeeded = Math.max(0, children.size() - 1);

		while (dividers.size() < dividersNeeded) {
			SplitDivider divider = new SplitDivider(this);
			dividers.add(divider);
			add(divider);
		}

		while (dividers.size() > dividersNeeded) {
			remove(dividers.remove(dividers.size() - 1));
		}

		revalidate();
		repaint();
	}

	/**
	 * Switch the weights to the current pixel sizes of the panels, if the split is laid out and up to date.
	 * <p>
	 * Weights are shares of the space left after the dividers, so adding or removing a divider would otherwise change
	 * every panel a little. Working in pixels lets us give or take exactly one divider's worth of space from a single
	 * panel. Pixel sizes work as weights because only the ratios between weights matter.
	 *
	 * @return True if the weights are now pixel sizes
	 */
	private boolean useCurrentSizesAsWeights() {
		// the sizes are only usable if nothing has changed since the last layout
		if (lastLayout == null || !lastLayout.matches(children, weights)) {
			return false;
		}

		int total = 0;

		for (int size : lastLayout.sizes) {
			total += size;
		}

		if (total <= 0) {
			return false;
		}

		for (int i = 0; i < children.size(); i++) {
			weights.set(i, (double) lastLayout.sizes[i]);
		}
		return true;
	}

	private double totalWeight() {
		double total = 0;

		for (double weight : weights) {
			total += weight;
		}
		return total;
	}

	private static double clampProportion(double proportion) {
		return Math.max(0.0, Math.min(1.0, proportion));
	}

	private int dividerSize() {
		int size = UIManager.getInt("SplitPane.dividerSize");

		if (size <= 0) {
			return DEFAULT_DIVIDER_SIZE;
		}
		return size;
	}

	private int sizeAlongSplit(Dimension size) {
		if (isHorizontal()) {
			return size.width;
		}
		return size.height;
	}

	private int sizeAcrossSplit(Dimension size) {
		if (isHorizontal()) {
			return size.height;
		}
		return size.width;
	}

	/**
	 * Lays the panels and dividers out in a row (horizontal) or column (vertical), sized from the weights
	 */
	private class SplitLayout implements LayoutManager {
		@Override
		public void addLayoutComponent(String name, Component comp) {
		}

		@Override
		public void removeLayoutComponent(Component comp) {
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			return combinedSize(Component::getPreferredSize);
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return combinedSize(Component::getMinimumSize);
		}

		/**
		 * Add up the sizes of the panels and dividers along the split, and take the largest size across it
		 */
		private Dimension combinedSize(Function<Component, Dimension> sizeOf) {
			int along = dividerSize() * dividers.size();
			int across = 0;

			for (DockingPanel child : children) {
				Dimension size = sizeOf.apply(child);

				along += sizeAlongSplit(size);
				across = Math.max(across, sizeAcrossSplit(size));
			}

			Insets insets = getInsets();

			if (isHorizontal()) {
				return new Dimension(along + insets.left + insets.right, across + insets.top + insets.bottom);
			}
			return new Dimension(across + insets.left + insets.right, along + insets.top + insets.bottom);
		}

		@Override
		public void layoutContainer(Container parent) {
			if (children.isEmpty()) {
				return;
			}

			Insets insets = getInsets();
			Dimension inside = new Dimension(getWidth() - insets.left - insets.right, getHeight() - insets.top - insets.bottom);

			int dividerSize = dividerSize();
			int available = sizeAlongSplit(inside) - dividerSize * dividers.size();
			int across = sizeAcrossSplit(inside);

			int[] sizes = SplitLayoutMath.distribute(available, weightArray(), minimumSizes());

			lastLayout = new LastLayout(children, weights, sizes);

			int position = 0;

			for (int i = 0; i < children.size(); i++) {
				place(children.get(i), position, sizes[i], across, insets);
				position += sizes[i];

				if (i < dividers.size()) {
					place(dividers.get(i), position, dividerSize, across, insets);
					position += dividerSize;
				}
			}
		}

		private void place(Component component, int position, int size, int across, Insets insets) {
			if (isHorizontal()) {
				component.setBounds(insets.left + position, insets.top, size, across);
			}
			else {
				component.setBounds(insets.left, insets.top + position, across, size);
			}
		}

		private double[] weightArray() {
			double[] array = new double[weights.size()];

			for (int i = 0; i < weights.size(); i++) {
				array[i] = weights.get(i);
			}
			return array;
		}

		private int[] minimumSizes() {
			int[] minimums = new int[children.size()];

			for (int i = 0; i < children.size(); i++) {
				minimums[i] = sizeAlongSplit(children.get(i).getMinimumSize());
			}
			return minimums;
		}
	}

	/**
	 * What the last layout of the split looked like
	 */
	private static class LastLayout {
		private final List<DockingPanel> children;
		private final List<Double> weights;
		private final int[] sizes;

		LastLayout(List<DockingPanel> children, List<Double> weights, int[] sizes) {
			this.children = new ArrayList<>(children);
			this.weights = new ArrayList<>(weights);
			this.sizes = sizes;
		}

		/**
		 * Check if the split still has the same panels and weights as when it was laid out
		 */
		boolean matches(List<DockingPanel> currentChildren, List<Double> currentWeights) {
			return children.equals(currentChildren) && weights.equals(currentWeights);
		}
	}

	/**
	 * A divider drag in progress. Holds the sizes of the two panels beside the divider and of every split inside them
	 * when the drag started.
	 */
	private static class DividerDrag {
		private final int index;
		private final int firstSize;
		private final int secondSize;
		private final Map<DockedSplitPanel, List<Double>> splitSizes = new HashMap<>();

		DividerDrag(int index, int firstSize, int secondSize) {
			this.index = index;
			this.firstSize = firstSize;
			this.secondSize = secondSize;
		}

		/**
		 * Switch every split inside the panel to pixel weights and remember them
		 */
		void saveSplitSizes(DockingPanel panel) {
			if (!(panel instanceof DockedSplitPanel)) {
				return;
			}

			DockedSplitPanel split = (DockedSplitPanel) panel;

			if (split.useCurrentSizesAsWeights()) {
				splitSizes.put(split, new ArrayList<>(split.weights));
			}

			for (DockingPanel child : split.children) {
				saveSplitSizes(child);
			}
		}

		boolean hasSavedSizes(DockedSplitPanel split) {
			return splitSizes.containsKey(split);
		}

		/**
		 * Put every split back the way it was when the drag started
		 */
		void restoreSplitSizes() {
			for (Map.Entry<DockedSplitPanel, List<Double>> entry : splitSizes.entrySet()) {
				DockedSplitPanel split = entry.getKey();

				split.weights.clear();
				split.weights.addAll(entry.getValue());
				split.layoutChanged();
			}
		}
	}
}
