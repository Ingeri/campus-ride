package controllers;

import views.Welcome;

public class Gui {
    public static void main(String[] args) {
        CampusController.initialize();
        Welcome well = new Welcome();
        well.setVisible(true);
    }
}
