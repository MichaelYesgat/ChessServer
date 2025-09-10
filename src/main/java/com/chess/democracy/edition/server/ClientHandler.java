// ClientHandler.java
package com.chess.democracy.edition.server;

import java.io.*;
import java.net.Socket;

/**
 * Handles individual client connections.
 * Manages message reception and broadcasting.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private int gameID;
    private String userName;
    private String team;
    private int userID;
    private final ServerController serverController;

    public int getGameID() {
        return gameID;
    }

    public String getTeam() {
        return team;
    }

    public String getUserName() {
        return userName;
    }

    public ClientHandler(Socket socket, ServerController serverController) {
        this.socket = socket;
        this.serverController = serverController;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            // Read initial info: gameID, userID, userName, team
            String initInfo = in.readLine();
            if (initInfo == null) {
                //Received null initInfo. Closing connection....
                closeConnections();
                return;
            }

            String[] parts = initInfo.split(":", 4);
            if (parts.length < 4) {
                // Invalid initInfo format. Closing connection...
                closeConnections();
                return;
            }

            try {
                gameID = Integer.parseInt(parts[0]);
                userID = Integer.parseInt(parts[1]);
                userName = parts[2];
                team = parts[3];
            } catch (NumberFormatException e) {
                // Invalid gameID or userID. Closing connection...
                closeConnections();
                return;
            }

            // Add this client to the game and team
            GameServer.addClient(gameID, team, this);

            // Notify others in the game
            GameServer.broadcastMessageToAll(gameID, "System", userName + " has joined the game.");

            // Log the message
            serverController.appendLog("User " + userName + " joined game " + gameID + " on team " + team);

            // Listen for messages
            String message;
            while ((message = in.readLine()) != null) {
                if (message.startsWith("MOVE_VOTE:")) {
                    String moveData = message.substring("MOVE_VOTE:".length());
                    GameServer.collectVote(gameID, team, this, moveData);
                } else if (message.startsWith("PROMOTION_VOTE:")) {
                    String promotionData = message.substring("PROMOTION_VOTE:".length());
                    GameServer.collectPromotionVote(gameID, team, this, promotionData);
                } else {
                    // Handle a chat message
                    GameServer.broadcastMessage(gameID, team, userName, message);
                }
            }
        } catch (IOException e) {
            serverController.appendLog("Connection error: " + e.getMessage());
        } finally {
            if (userName != null) {
                GameServer.removeClient(gameID, team, this);

                // Log the message
                serverController.appendLog("User " + userName + " left game " + gameID + " from team " + team);

                // Notify other clients
                GameServer.broadcastMessageToAll(gameID, "System", userName + " has left the game.");
            }
            closeConnections();
        }
    }

    public void sendMessage(String message) {
        out.println(message);
        out.flush(); // Ensure the message is sent immediately
    }

    private void closeConnections() {
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            // Ignore exceptions on close
        }
    }
}
