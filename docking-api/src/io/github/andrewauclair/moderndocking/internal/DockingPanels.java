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

import io.github.andrewauclair.moderndocking.api.DockingAPI;
import io.github.andrewauclair.moderndocking.settings.Settings;

/**
 * Creates the right kind of DockingPanel for a newly docked dockable
 */
public final class DockingPanels {
	private DockingPanels() {
	}

	/**
	 * Create the panel that holds a dockable when it's docked on its own
	 *
	 * @param docking The docking instance
	 * @param wrapper The dockable being docked
	 * @param anchor The anchor the new panel belongs to
	 * @return An anchor panel for anchors, a tabbed panel in always-display-tabs mode, otherwise a simple panel
	 */
	public static DockingPanel createPanel(DockingAPI docking, DockableWrapper wrapper, String anchor) {
		if (wrapper.isAnchor()) {
			return new DockedAnchorPanel(docking, wrapper);
		}

		if (Settings.alwaysDisplayTabsMode()) {
			return new DockedTabbedPanel(docking, wrapper, anchor);
		}

		return new DockedSimplePanel(docking, wrapper, anchor);
	}
}
