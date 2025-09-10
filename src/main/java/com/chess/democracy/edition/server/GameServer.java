// GameServer.java
package com.chess.democracy.edition.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GameServer {
    private static GameServer instance = null;
    private final ServerSocket serverSocket;
    private final ExecutorService executor;
    private boolean isRunning = false;
    private final ServerController serverController;

    // Map of gameID to Map of a team to TeamPromotionVotes
    private static final ConcurrentHashMap<Integer, ConcurrentHashMap<String, TeamPromotionVotes>> gamePromotionVotes = new ConcurrentHashMap<>();

    // Map of gameID to Map of a team to set of client handlers
    private static final ConcurrentHashMap<Integer, ConcurrentHashMap<String, Set<ClientHandler>>> gameClients = new ConcurrentHashMap<>();

    // Map of gameID to Map of a team to TeamVotes
    private static final ConcurrentHashMap<Integer, ConcurrentHashMap<String, TeamVotes>> gameVotes = new ConcurrentHashMap<>();


    // Private constructor for Singleton
    private GameServer(String ipAddress, int port, ServerController serverController) throws IOException {
        this.serverController = serverController; // Add this line
        serverSocket = new ServerSocket(port, 50, java.net.InetAddress.getByName(ipAddress));
        executor = Executors.newCachedThreadPool();
        isRunning = true;
        acceptClients();
    }

    public static void collectPromotionVote(int gameID, String team, ClientHandler client, String promotionData) {
        ConcurrentHashMap<String, TeamPromotionVotes> teamPromotionVotesMap = gamePromotionVotes.computeIfAbsent(gameID, k -> new ConcurrentHashMap<>());
        TeamPromotionVotes teamPromotionVotes = teamPromotionVotesMap.computeIfAbsent(team, k -> {
            int totalPlayers = getTeamPlayerCount(gameID, team);
            return new TeamPromotionVotes(gameID, team, totalPlayers);
        });
        teamPromotionVotes.addPromotionVote(client, promotionData);
    }

    public static void removePromotionVotes(int gameID, String team) {
        ConcurrentHashMap<String, TeamPromotionVotes> teamPromotionVotesMap = gamePromotionVotes.get(gameID);
        if (teamPromotionVotesMap != null) {
            teamPromotionVotesMap.remove(team);
            if (teamPromotionVotesMap.isEmpty()) {
                gamePromotionVotes.remove(gameID);
            }
        }
    }


    public static void collectVote(int gameID, String team, ClientHandler client, String moveData) {
        ConcurrentHashMap<String, TeamVotes> teamVotesMap = gameVotes.computeIfAbsent(gameID, k -> new ConcurrentHashMap<>());
        TeamVotes teamVotes = teamVotesMap.computeIfAbsent(team, k -> {
            int totalPlayers = getTeamPlayerCount(gameID, team);
            return new TeamVotes(gameID, team, totalPlayers);
        });
        teamVotes.addVote(client, moveData);
    }


    public static void broadcastMessageToTeam(int gameID, String team, String message) {
        ConcurrentHashMap<String, Set<ClientHandler>> teamClients = gameClients.get(gameID);
        if (teamClients != null) {
            Set<ClientHandler> clients = teamClients.get(team);
            if (clients != null) {
                for (ClientHandler client : clients) {
                    client.sendMessage(message);
                }
            }
        }
    }

    public static int getTeamPlayerCount(int gameID, String team) {
        ConcurrentHashMap<String, Set<ClientHandler>> teamClients = gameClients.get(gameID);
        if (teamClients != null) {
            Set<ClientHandler> clients = teamClients.get(team);
            if (clients != null) {
                return clients.size();
            }
        }
        return 0;
    }

    public static synchronized GameServer getInstance(String ipAddress, int port, ServerController serverController) throws IOException {
        if (instance == null) {
            instance = new GameServer(ipAddress, port, serverController);
        } else {
            // Log the message
            serverController.appendLog("Server is already running.");
        }
        return instance;
    }

    public static synchronized GameServer getInstance() {
        return instance;
    }

    private void acceptClients() {
        executor.execute(() -> {
            // Log the message
            serverController.appendLog("Server is accepting clients...");
            while (isRunning) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    // Log the message
                    serverController.appendLog("New client connected: " + clientSocket.getInetAddress());
                    ClientHandler handler = new ClientHandler(clientSocket, serverController); // Pass serverController
                    executor.execute(handler);
                } catch (IOException e) {
                    if (isRunning) {
                        // Log the message
                        serverController.appendLog("Error accepting client: " + e.getMessage());
                    }
                }
            }
        });
    }

    public static void broadcastMessage(int gameID, String team, String sender, String message) {
        ConcurrentHashMap<String, Set<ClientHandler>> teamClients = gameClients.get(gameID);
        if (teamClients != null) {
            Set<ClientHandler> clients = teamClients.get(team);
            if (clients != null) {
                String fullMessage = sender + ": " + message;
                for (ClientHandler client : clients) {
                    client.sendMessage(fullMessage);
                }
            }
        }
    }

    public static void addClient(int gameID, String team, ClientHandler client) {
        gameClients.computeIfAbsent(gameID, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(team, k -> ConcurrentHashMap.newKeySet())
                .add(client);
    }

    public static void removeClient(int gameID, String team, ClientHandler client) {
        ConcurrentHashMap<String, Set<ClientHandler>> teamClients = gameClients.get(gameID);
        if (teamClients != null) {
            Set<ClientHandler> clients = teamClients.get(team);
            if (clients != null) {
                clients.remove(client);
                if (clients.isEmpty()) {
                    teamClients.remove(team);
                }
            }
            if (teamClients.isEmpty()) {
                gameClients.remove(gameID);
            }
        }

        // Update TeamPromotionVotes for promotion votes
        ConcurrentHashMap<String, TeamPromotionVotes> teamPromotionVotesMap = gamePromotionVotes.get(gameID);
        if (teamPromotionVotesMap != null) {
            TeamPromotionVotes teamPromotionVotes = teamPromotionVotesMap.get(team);
            if (teamPromotionVotes != null) {
                teamPromotionVotes.removeClient(client);
                if (teamPromotionVotes.getTotalPlayers() == 0) {
                    teamPromotionVotesMap.remove(team);
                }
            }
            if (teamPromotionVotesMap.isEmpty()) {
                gamePromotionVotes.remove(gameID);
            }
        }
    }


    public static void broadcastMessageToAll(int gameID, String sender, String message) {
        ConcurrentHashMap<String, Set<ClientHandler>> teamClients = gameClients.get(gameID);
        if (teamClients != null) {
            String fullMessage = sender + ": " + message;
            for (Set<ClientHandler> clients : teamClients.values()) {
                for (ClientHandler client : clients) {
                    client.sendMessage(fullMessage);
                }
            }
        }
    }

    public static void broadcastRawMessageToAll(int gameID, String message) {
        ConcurrentHashMap<String, Set<ClientHandler>> teamClients = gameClients.get(gameID);
        if (teamClients != null) {
            for (Set<ClientHandler> clients : teamClients.values()) {
                for (ClientHandler client : clients) {
                    client.sendMessage(message);
                }
            }
        }
    }

    public void stopServer() {
        isRunning = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            if (executor != null && !executor.isShutdown()) {
                executor.shutdownNow();
            }
            // Log the message
            serverController.appendLog("Server stopped.");
            instance = null;
        } catch (IOException e) {
            // Log the message
            serverController.appendLog("Error stopping server: " + e.getMessage());
        }
    }
}
