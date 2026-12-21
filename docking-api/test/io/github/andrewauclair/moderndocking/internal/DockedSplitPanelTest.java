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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.andrewauclair.moderndocking.Dockable;
import io.github.andrewauclair.moderndocking.DockingRegion;
import io.github.andrewauclair.moderndocking.api.DockingAPI;
import io.github.andrewauclair.moderndocking.api.RootDockingPanelAPI;
import io.github.andrewauclair.moderndocking.layouts.DockingLayoutNode;
import io.github.andrewauclair.moderndocking.layouts.DockingSimplePanelNode;
import io.github.andrewauclair.moderndocking.layouts.DockingSplitPanelNode;
import io.github.andrewauclair.moderndocking.layouts.WindowLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the split behavior with real Swing components. These need a display, run them under Xvfb on Linux CI.
 */
class DockedSplitPanelTest {
	private static final int WIDTH = 1000;
	private static final int HEIGHT = 600;

	private JFrame frame;
	private DockingAPI docking;
	private TestDockable a;
	private TestDockable b;
	private TestDockable c;
	private TestDockable d;

	static class TestDockable extends JPanel implements Dockable {
		private final String id;

		TestDockable(String id) {
			this.id = id;
		}

		@Override
		public String getPersistentID() {
			return id;
		}

		@Override
		public String getTabText() {
			return id;
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");

		onEdt(() -> {
			frame = new JFrame();
			docking = new DockingAPI(frame) {
			};
			RootDockingPanelAPI root = new RootDockingPanelAPI(docking, frame) {
			};
			frame.add(root);
			frame.setSize(WIDTH, HEIGHT);
			// gives the frame a native peer so it can be laid out, without putting it on screen
			frame.addNotify();

			a = register("a");
			b = register("b");
			c = register("c");
			d = register("d");

			docking.dock(a, frame);
		});
	}

	@AfterEach
	void tearDown() throws Exception {
		if (frame != null) {
			onEdt(() -> {
				docking.uninitialize();
				frame.dispose();
			});
		}
	}

	@Test
	void dockingBesideInASplitAddsASiblingInsteadOfNesting() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, b, DockingRegion.EAST, 0.5);

			DockedSplitPanel split = rootSplit();

			assertEquals(JSplitPane.HORIZONTAL_SPLIT, split.getOrientation());
			assertEquals(List.of("a", "b", "c"), ids(split.getChildren()));
		});
	}

	@Test
	void dockingAcrossASplitNestsANewSplit() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, b, DockingRegion.SOUTH, 0.5);

			DockedSplitPanel split = rootSplit();
			DockedSplitPanel nested = (DockedSplitPanel) split.getChildren().get(1);

			assertEquals(JSplitPane.VERTICAL_SPLIT, nested.getOrientation());
			assertEquals(List.of("b", "c"), ids(nested.getChildren()));
		});
	}

	@Test
	void dockingOnlyTakesSpaceFromTheTarget() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			layOut();
			int widthOfA = a.getWidth();

			docking.dock(c, b, DockingRegion.EAST, 0.5);
			layOut();

			assertEquals(widthOfA, a.getWidth());
		});
	}

	@Test
	void undockingGivesSpaceBackToThePanelItCameFrom() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.6);
			docking.dock(c, b, DockingRegion.EAST, 0.5);
			List<Double> before = rootSplit().getWeights();

			docking.dock(d, b, DockingRegion.WEST, 0.3);
			docking.undock(d);

			assertWeights(before, rootSplit().getWeights());
		});
	}

	@Test
	void dockingAndUndockingOnScreenLeavesTheOtherPanelsExactlyWhereTheyWere() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.6);
			docking.dock(c, b, DockingRegion.EAST, 0.5);
			layOut();

			DockedSplitPanel split = rootSplit();
			int widthOfA = split.childSize(0);
			int widthOfB = split.childSize(1);
			int widthOfC = split.childSize(2);

			docking.dock(d, b, DockingRegion.WEST, 0.3);
			layOut();

			assertEquals(widthOfA, split.childSize(0));
			assertEquals(widthOfC, split.childSize(3));

			docking.undock(d);
			layOut();

			assertEquals(widthOfA, split.childSize(0));
			assertEquals(widthOfB, split.childSize(1));
			assertEquals(widthOfC, split.childSize(2));
		});
	}

	@Test
	void dockingToTheEdgeOfTheWindowJoinsASplitRunningTheSameDirection() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, frame, DockingRegion.WEST, 0.25);

			assertEquals(List.of("c", "a", "b"), ids(rootSplit().getChildren()));
			assertWeights(List.of(0.25, 0.375, 0.375), rootSplit().getWeights());
		});
	}

	@Test
	void dockingToTheEdgeOfTheWindowAcrossASplitWrapsIt() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, frame, DockingRegion.SOUTH, 0.25);

			DockedSplitPanel split = rootSplit();

			assertEquals(JSplitPane.VERTICAL_SPLIT, split.getOrientation());
			assertTrue(split.getChildren().get(0) instanceof DockedSplitPanel);
			assertEquals(List.of("c"), ids(split.getChildren().subList(1, 2)));
		});
	}

	@Test
	void undockingTheLastPanelOfANestedSplitFlattensItAgain() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, b, DockingRegion.EAST, 0.5);
			docking.dock(d, b, DockingRegion.SOUTH, 0.5);
			docking.undock(d);

			assertEquals(List.of("a", "b", "c"), ids(rootSplit().getChildren()));
		});
	}

	@Test
	void collapsingANestedSplitLeavesThePanelsWhereTheyWere() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, b, DockingRegion.SOUTH, 0.5);
			docking.dock(d, c, DockingRegion.EAST, 0.4);
			layOut();

			int widthOfA = rootSplit().childSize(0);
			int widthOfC = SwingUtilities.getAncestorOfClass(DockedSimplePanel.class, c).getWidth();
			int widthOfD = SwingUtilities.getAncestorOfClass(DockedSimplePanel.class, d).getWidth();

			// removing b leaves the vertical split with one panel, the split holding c and d, which joins the root split
			docking.undock(b);
			layOut();

			DockedSplitPanel split = rootSplit();

			assertEquals(List.of("a", "c", "d"), ids(split.getChildren()));
			assertEquals(widthOfA, split.childSize(0));
			assertEquals(widthOfC, split.childSize(1));
			assertEquals(widthOfD, split.childSize(2));
		});
	}

	@Test
	void undockingDownToOnePanelRemovesTheSplit() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.undock(b);

			assertTrue(root().getPanel() instanceof DockedSimplePanel);
		});
	}

	@Test
	void splitsAreSizedBeforeTheyAreShown() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.25);
			layOut();

			DockedSplitPanel split = rootSplit();
			int available = split.getWidth() - divider(split);

			assertTrue(!frame.isShowing());
			assertTrue(available > 0);
			assertEquals(available * 0.75, split.childSize(0), 1.0);
			assertEquals(available * 0.25, split.childSize(1), 1.0);
		});
	}

	@Test
	void draggingADividerOnlyResizesThePanelsBesideIt() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.6);
			docking.dock(c, b, DockingRegion.EAST, 0.5);
			layOut();

			DockedSplitPanel split = rootSplit();
			int widthOfC = split.childSize(2);
			int widthOfA = split.childSize(0);
			int widthOfB = split.childSize(1);

			drag(split, 0, 40);
			layOut();

			assertEquals(widthOfA + 40, split.childSize(0));
			assertEquals(widthOfB - 40, split.childSize(1));
			assertEquals(widthOfC, split.childSize(2));
		});
	}

	@Test
	void draggingADividerStopsAtTheMinimumSize() throws Exception {
		onEdt(() -> {
			b.setMinimumSize(new Dimension(200, 0));
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			layOut();

			DockedSplitPanel split = rootSplit();
			int widthOfA = split.childSize(0);
			int widthOfB = split.childSize(1);

			drag(split, 0, 10_000);
			layOut();

			assertEquals(split.getChildren().get(1).getMinimumSize().width, split.childSize(1));
		});
	}

	@Test
	void shrinkingTheWindowKeepsPanelsAtTheirMinimumSize() throws Exception {
		onEdt(() -> {
			a.setMinimumSize(new Dimension(300, 0));
			docking.dock(b, a, DockingRegion.EAST, 0.8);
			layOut();

			frame.setSize(500, HEIGHT);
			layOut();

			DockedSplitPanel split = rootSplit();

			assertTrue(split.childSize(0) >= split.getChildren().get(0).getMinimumSize().width);
		});
	}

	@Test
	void savedLayoutsRestoreFlat() throws Exception {
		onEdt(() -> {
			docking.dock(b, a, DockingRegion.EAST, 0.5);
			docking.dock(c, b, DockingRegion.EAST, 0.5);
			docking.dock(d, c, DockingRegion.EAST, 0.25);
			List<Double> before = rootSplit().getWeights();

			WindowLayout layout = docking.getDockingState().getWindowLayout(frame);
			docking.getDockingState().restoreWindowLayout(frame, layout);

			assertEquals(List.of("a", "b", "c", "d"), ids(rootSplit().getChildren()));
			assertWeights(before, rootSplit().getWeights());
		});
	}

	@Test
	void layoutsFromEarlierVersionsRestoreFlat() throws Exception {
		onEdt(() -> {
			// what 1.4 saves for a, b and c side by side: a split holding a and a split holding b and c
			DockingLayoutNode rest = new DockingSplitPanelNode(docking, simpleNode("b"), simpleNode("c"), JSplitPane.HORIZONTAL_SPLIT, 0.5, "");
			DockingLayoutNode rootNode = new DockingSplitPanelNode(docking, simpleNode("a"), rest, JSplitPane.HORIZONTAL_SPLIT, 0.5, "");

			WindowLayout layout = docking.getDockingState().getWindowLayout(frame);
			WindowLayout oldLayout = new WindowLayout(frame, rootNode);
			oldLayout.setSize(layout.getSize());

			docking.getDockingState().restoreWindowLayout(frame, oldLayout);

			assertEquals(List.of("a", "b", "c"), ids(rootSplit().getChildren()));
			assertWeights(List.of(0.5, 0.25, 0.25), rootSplit().getWeights());
		});
	}

	@Test
	void randomDockingKeepsTheSplitsFlatAndConsistent() throws Exception {
		onEdt(() -> {
			List<TestDockable> dockables = new ArrayList<>(List.of(a, b, c, d));

			for (int i = 0; i < 6; i++) {
				dockables.add(register("extra" + i));
			}

			Random random = new Random(42);
			DockingRegion[] regions = DockingRegion.values();

			for (int step = 0; step < 500; step++) {
				List<TestDockable> docked = new ArrayList<>();
				List<TestDockable> undocked = new ArrayList<>();

				for (TestDockable dockable : dockables) {
					if (docking.isDocked(dockable)) {
						docked.add(dockable);
					}
					else {
						undocked.add(dockable);
					}
				}

				String action;

				if (!undocked.isEmpty() && (docked.size() < 2 || random.nextBoolean())) {
					TestDockable source = undocked.get(random.nextInt(undocked.size()));
					TestDockable target = docked.get(random.nextInt(docked.size()));
					DockingRegion region = regions[random.nextInt(regions.length)];
					double proportion = 0.1 + random.nextDouble() * 0.8;

					if (random.nextInt(4) == 0) {
						action = "dock " + source.id + " to the window " + region;
						docking.dock(source, frame, region, proportion);
					}
					else {
						action = "dock " + source.id + " " + region + " of " + target.id;
						docking.dock(source, target, region, proportion);
					}
				}
				else {
					TestDockable dockable = docked.get(random.nextInt(docked.size()));

					action = "undock " + dockable.id;
					docking.undock(dockable);
				}

				// lay out on some steps only, so both the weight and the pixel paths get exercised
				if (random.nextBoolean()) {
					layOut();
				}

				checkTree(root().getPanel(), null, "step " + step + " (" + action + ")");
				assertEquals(countDocked(dockables), countInTree(root().getPanel()), "step " + step + " (" + action + "): docked dockables in the tree");
			}
		});
	}

	/**
	 * Splits have at least two panels, never hold a split running the same direction, and every panel is a Swing child of its split
	 */
	private static void checkTree(DockingPanel panel, DockedSplitPanel parent, String step) {
		if (parent != null) {
			assertSame(parent, panel.getParent(), step + ": Swing parent of " + panel.getClass().getSimpleName());
		}

		if (!(panel instanceof DockedSplitPanel)) {
			return;
		}

		DockedSplitPanel split = (DockedSplitPanel) panel;

		assertTrue(split.getChildren().size() >= 2, step + ": split with " + split.getChildren().size() + " panels");
		assertEquals(split.getChildren().size(), split.getWeights().size(), step + ": one weight per panel");

		if (parent != null) {
			assertTrue(parent.getOrientation() != split.getOrientation(), step + ": split nested in a split running the same direction");
		}

		for (DockingPanel child : split.getChildren()) {
			checkTree(child, split, step);
		}
	}

	private int countDocked(List<TestDockable> dockables) {
		int count = 0;

		for (TestDockable dockable : dockables) {
			if (docking.isDocked(dockable)) {
				count++;
			}
		}
		return count;
	}

	private static int countInTree(DockingPanel panel) {
		if (panel instanceof DockedSimplePanel) {
			return 1;
		}

		if (panel instanceof DockedTabbedPanel) {
			return ((DockedTabbedPanel) panel).getDockables().size();
		}

		int count = 0;

		if (panel instanceof DockedSplitPanel) {
			for (DockingPanel child : panel.getChildren()) {
				count += countInTree(child);
			}
		}
		return count;
	}

	@Test
	void draggingADividerOnlyResizesNestedPanelsTouchingIt() throws Exception {
		onEdt(() -> {
			// a and b side by side, c below both of them, explorer to the right of all three
			TestDockable explorer = register("explorer");

			docking.dock(b, a, DockingRegion.EAST, 0.4);
			docking.dock(c, frame, DockingRegion.SOUTH, 0.5);
			docking.dock(explorer, frame, DockingRegion.EAST, 0.4);
			layOut();

			DockedSplitPanel outer = rootSplit();
			int widthOfA = widthOf(a);
			int widthOfB = widthOf(b);
			int widthOfC = widthOf(c);
			int widthOfExplorer = widthOf(explorer);

			outer.startDividerDrag(0);
			outer.dragDivider(-60);
			layOut();

			// a doesn't touch the divider, b and c do
			assertEquals(widthOfA, widthOf(a));
			assertEquals(widthOfB - 60, widthOf(b));
			assertEquals(widthOfC - 60, widthOf(c));
			assertEquals(widthOfExplorer + 60, widthOf(explorer));

			// dragging back to where the drag started puts everything back
			outer.dragDivider(0);
			layOut();

			assertEquals(widthOfA, widthOf(a));
			assertEquals(widthOfB, widthOf(b));
			assertEquals(widthOfC, widthOf(c));
		});
	}

	@Test
	void anEdgePanelAtItsMinimumPushesThePanelsBehindIt() throws Exception {
		onEdt(() -> {
			TestDockable explorer = register("explorer");

			docking.dock(b, a, DockingRegion.EAST, 0.4);
			docking.dock(c, frame, DockingRegion.SOUTH, 0.5);
			docking.dock(explorer, frame, DockingRegion.EAST, 0.4);
			layOut();

			DockedSplitPanel outer = rootSplit();
			int widthOfA = widthOf(a);

			drag(outer, 0, -10_000);

			DockingPanel panelOfB = (DockingPanel) SwingUtilities.getAncestorOfClass(DockedSimplePanel.class, b);

			assertEquals(panelOfB.getMinimumSize().width, widthOf(b));
			assertTrue(widthOf(a) < widthOfA);
		});
	}

	private void drag(DockedSplitPanel split, int divider, int distance) {
		split.startDividerDrag(divider);
		split.dragDivider(distance);
		layOut();
	}

	private static int widthOf(TestDockable dockable) {
		return SwingUtilities.getAncestorOfClass(DockedSimplePanel.class, dockable).getWidth();
	}

	private TestDockable register(String id) {
		TestDockable dockable = new TestDockable(id);
		docking.registerDockable(dockable);
		return dockable;
	}

	private DockingSimplePanelNode simpleNode(String id) {
		return new DockingSimplePanelNode(docking, id, TestDockable.class.getTypeName(), "", id, id, new java.util.HashMap<>());
	}

	private InternalRootDockingPanel root() {
		return DockingComponentUtils.rootForWindow(docking, frame);
	}

	private DockedSplitPanel rootSplit() {
		DockingPanel panel = root().getPanel();
		assertTrue(panel instanceof DockedSplitPanel, "expected a split at the root, found " + panel);
		return (DockedSplitPanel) panel;
	}

	private void layOut() {
		frame.validate();
	}

	private static int divider(DockedSplitPanel split) {
		return split.getWidth() - split.childSize(0) - split.childSize(1);
	}

	private static List<String> ids(List<DockingPanel> panels) {
		List<String> ids = new ArrayList<>();

		for (DockingPanel panel : panels) {
			assertTrue(panel instanceof DockedSimplePanel, "expected a simple panel, found " + panel);
			ids.add(((DockedSimplePanel) panel).getWrapper().getDockable().getPersistentID());
		}
		return ids;
	}

	private static void assertWeights(List<Double> expected, List<Double> actual) {
		assertEquals(expected.size(), actual.size(), "number of panels");

		double expectedTotal = 0;
		double actualTotal = 0;

		for (int i = 0; i < expected.size(); i++) {
			expectedTotal += expected.get(i);
			actualTotal += actual.get(i);
		}

		for (int i = 0; i < expected.size(); i++) {
			assertEquals(expected.get(i) / expectedTotal, actual.get(i) / actualTotal, 0.0001, "weight of panel " + i);
		}
	}

	private interface EdtTask {
		void run() throws Exception;
	}

	private static void onEdt(EdtTask task) throws Exception {
		Exception[] failure = new Exception[1];
		Error[] error = new Error[1];

		SwingUtilities.invokeAndWait(() -> {
			try {
				task.run();
			}
			catch (Exception e) {
				failure[0] = e;
			}
			catch (Error e) {
				error[0] = e;
			}
		});

		if (error[0] != null) {
			throw error[0];
		}
		if (failure[0] != null) {
			throw failure[0];
		}
	}
}
