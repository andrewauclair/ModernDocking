/**
 * Module for the Modern Docking framework
 */
module modern_docking.single_app {
	requires transitive modern_docking.api;
	requires transitive java.desktop;
    requires java.logging;

    exports io.github.andrewauclair.moderndocking.app;
}