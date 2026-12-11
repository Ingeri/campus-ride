package views;

import javax.swing.JFrame;

/** Opens one application screen while carrying over the current window's display state. */
final class WindowNavigation {
    private WindowNavigation() { }

    static void open(JFrame current, JFrame next) {
        if ((current.getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH) {
            next.setExtendedState(next.getExtendedState() | JFrame.MAXIMIZED_BOTH);
        } else {
            next.setLocationRelativeTo(current);
        }
        next.setVisible(true);
        current.dispose();
    }
}
