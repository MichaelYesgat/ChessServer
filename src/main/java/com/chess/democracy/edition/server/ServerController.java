// ServerController.java
package com.chess.democracy.edition.server;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.io.IOException;

/**
 * Controller class for the Server GUI.
 */

public class ServerController {

    @FXML
    private TextField ipAddressField;

    @FXML
    private TextField portField;

    @FXML
    private Button startServerButton;

    @FXML
    private Button stopServerButton;

    @FXML
    private TextArea logArea;

    private GameServer gameServer;


    @FXML
    public void initialize() {
        // Set default IP address and port
        ipAddressField.setText("localhost"); // Default IP address
        portField.setText("5555"); // Default port number

        // Initially disable the Stop Server button
        stopServerButton.setDisable(true);
    }

    public void startServer() {
        String ipAddress = ipAddressField.getText().trim();
        int port;

        try {
            port = Integer.parseInt(portField.getText().trim());
            if (!isValidPort(port)) {
                appendLog("Port number must be between 1 and 65535.");
                return;
            }
        } catch (NumberFormatException e) {
            appendLog("Invalid port number: " + portField.getText());
            return;
        }

        // Start server in a new thread to keep GUI responsive
        new Thread(() -> {
            try {
                gameServer = GameServer.getInstance(ipAddress, port, this); // Pass 'this' to start server in a new thread to keep GUI responsive, for some reason it was crashing the server GUI
                Platform.runLater(() -> {
                    appendLog("Server started on " + ipAddress + ":" + port);
                    startServerButton.setDisable(true);
                    stopServerButton.setDisable(false);
                    ipAddressField.setDisable(true);
                    portField.setDisable(true);
                });
            } catch (IOException e) {
                Platform.runLater(() -> appendLog("Failed to start server: " + e.getMessage()));
            }
        }).start();
    }


    public void stopServer() {
        if (gameServer != null) {
            gameServer.stopServer();
            startServerButton.setDisable(false);
            stopServerButton.setDisable(true);
            ipAddressField.setDisable(false);
            portField.setDisable(false);
            gameServer = null;
        } else {
            appendLog("Server is not running.");
        }
    }

    void appendLog(String message) {
        Platform.runLater(() -> logArea.appendText(message + "\n"));
    }

    private boolean isValidPort(int port) {
        return port > 0 && port <= 65535;
    }
}
