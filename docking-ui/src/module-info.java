/**
 * Module for the Modern Docking framework
 */
module modern_docking.ui_ext {
	requires transitive modern_docking.api;
	requires transitive java.desktop;
	requires com.formdev.flatlaf.extras;

	exports io.github.andrewauclair.moderndocking.ext.ui;
}