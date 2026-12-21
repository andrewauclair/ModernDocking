#####################
User Facing Features
#####################


Users of your application will interact with several UI components provided by Modern Docking.
The framework is built around tabbed panes and split panels to provide the docking layouts.
The positioning of the applications dockable components within these tabs and splits is done by dragging the dockables.
When the dockable is being dragged it will float above the window of the application and show Docking Handles and Docking Regions.
Docking Handles allow the user to place the dockable precisely where they want it and Docking Regions provide extra visual feedback of this action.
Docking Regions are also a quick way to "snap" dockables into place without needing to precisely drag to a Docking Handle.

-----------------------------
Using Docking Handles to Dock
-----------------------------

When dragging a dockable hovering over another dockable will display docking handles in the center of the dockable.
These handles provide easy access to dock to the North, South, East and West regions.



.. image:: images/docking_handles.gif

The dockable can also be docked to any of these regions by hovering over the region itself and dropping the dockable.


.. image:: images/docking_regions.gif

The root also has North, South, East and West handles to dock the dockable directly to the root of the panel.


.. image:: images/root_docking_handles.gif

-----------------------------
Adjusting Split
-----------------------------

Splits can be adjusted and perform continuous layout. Dragging a divider only resizes the panels that touch it: the two
panels on either side of it and, inside those, only the panels along the edge that moves. Panels further from the divider
keep their size. The drag stops when the panels can't get any smaller. Double-clicking a divider gives the two panels beside
it equal space.

Splits stay flat. Docking a dockable beside one that is already in a row or column adds it to that row or column, so every
divider can be moved on its own. Docking takes space only from the dockable that was docked beside, and undocking gives it back.


.. image:: images/adjusting_split.gif

-----------------------------
Creating Tab Group
-----------------------------

Panels can be grouped into tabbed panes by dragging a dockable to the center region of another dockable.


.. image:: images/creating_tab_group.gif

-----------------------------
Closing Panels
-----------------------------

Panels can be closed using the X button on their headers. This option can be disabled in the source code.
Test

.. image:: images/close_panel.gif

-----------------------------
Floating a Panel
-----------------------------

Panels can be floated as their own window by dragging them by their header and dropping them outside the frame.
This creates a new JFrame with the dockable in it. More dockables can then be docked to this dockable.


.. image:: images/floating_panel.gif

-----------------------------
Auto Hide a Panel
-----------------------------

Panels can be set to Auto Hide with View Mode > Auto Hide from the settings button on the panel header.
This option will display the panel on a side toolbar as a button which can be pressed to display the panel.
Clicking the button again, or clicking off the panel, will return it to the toolbar. To return the panel to
normal, select the View Mode > Auto Hide option again to deselect it.

.. image:: images/pinning_panel.gif


-----------------------------
Option Panel in New Window
-----------------------------

Panels can be opened in their own window using View Mode > Window.

.. image:: images/new_window.gif


-----------------------------
Additional Settings Options
-----------------------------

Display custom settings options on the settings menu.


.. image:: images/has_more_options.gif