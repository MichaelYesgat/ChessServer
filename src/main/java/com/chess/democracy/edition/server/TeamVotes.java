package com.chess.democracy.edition.server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


class TeamVotes {
    private final ConcurrentHashMap<String, Integer> votes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ClientHandler, String> clientsVotes = new ConcurrentHashMap<>();

    private int totalPlayers;
    private final int gameID;
    private final String team;

    public TeamVotes(int gameID, String team, int totalPlayers) {
        this.gameID = gameID;
        this.team = team;
        this.totalPlayers = totalPlayers;
    }

    public synchronized void addVote(ClientHandler client, String moveData) {
        if (clientsVotes.containsKey(client)) {
            // Client has already voted
            return;
        }
        clientsVotes.put(client, moveData);
        votes.merge(moveData, 1, Integer::sum);

        // Notify other clients that a vote has been cast
        GameServer.broadcastMessageToTeam(gameID, team, "VOTE_NOTIFICATION:" + client.getUserName());

        // Check if all players have voted
        if (clientsVotes.size() == totalPlayers) {
            determineWinningMove();
        }
    }

    private void determineWinningMove() {
        if (votes.isEmpty()) {
            // No votes received, possibly because all clients left
            return;
        }

        // Find the move with the highest votes
        String winningMove = votes.entrySet()
                .stream()
                .max(Map.Entry.comparingByValue())
                .get()
                .getKey();

        // Send the winning move to all clients
        GameServer.broadcastRawMessageToAll(gameID, "MOVE_RESULT:" + winningMove);

        // Reset votes for the next turn
        votes.clear();
        clientsVotes.clear();
    }

    public synchronized void removeClient(ClientHandler client) {
        if (clientsVotes.containsKey(client)) {
            String moveData = clientsVotes.remove(client);
            votes.computeIfPresent(moveData, (k, v) -> v - 1 == 0 ? null : v - 1);
        }
        totalPlayers--;

        // Check if all remaining players have voted
        if (clientsVotes.size() == totalPlayers && totalPlayers > 0) {
            determineWinningMove();
        }
    }
}
