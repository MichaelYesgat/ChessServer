// ChessServer.java
package com.chess.democracy.edition.server;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Entry point for the Chess Server application.
 */
public class ChessServer extends Application {

    // Keep a reference to FXMLLoader to access the controller in stop()
    private FXMLLoader loader;

    @Override
    public void start(Stage primaryStage) throws Exception {
        // Use an absolute path to FXML
        loader = new FXMLLoader(getClass().getResource("ServerGUI.fxml"));
        Parent root = loader.load();
        primaryStage.setTitle("Chess Server");
        primaryStage.setScene(new Scene(root, 500, 1000));
        primaryStage.setResizable(false);
        primaryStage.show();
    }

    @Override
    public void stop() throws Exception {
        // Ensure server is stopped when GUI is closed
        if (loader != null) {
            ServerController controller = loader.getController();
            controller.stopServer();
        }
        super.stop();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
