package com.chess.democracy.edition.server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

class TeamPromotionVotes {
    private final ConcurrentHashMap<String, Integer> votes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ClientHandler, String> clientsVotes = new ConcurrentHashMap<>();

    private int totalPlayers;
    private final int gameID;
    private final String team;

    public TeamPromotionVotes(int gameID, String team, int totalPlayers) {
        this.gameID = gameID;
        this.team = team;
        this.totalPlayers = totalPlayers;
    }

    public synchronized void addPromotionVote(ClientHandler client, String promotionData) {
        if (clientsVotes.containsKey(client)) {
            // Client has already voted
            return;
        }

        String[] parts = promotionData.split(":");
        if (parts.length != 3) {
            // Invalid promotion data
            return;
        }
        String pawnPosition = parts[0] + ":" + parts[1]; // e.g., "6:0"
        String promotionPieceType = parts[2];

        clientsVotes.put(client, promotionData);
        votes.merge(promotionPieceType, 1, Integer::sum);

        // Notify other clients that a vote has been cast
        GameServer.broadcastMessageToTeam(gameID, team, "VOTE_NOTIFICATION:" + client.getUserName());

        // Check if all players have voted
        if (clientsVotes.size() == totalPlayers) {
            determineWinningPromotion();
        }
    }

    private void determineWinningPromotion() {
        if (votes.isEmpty()) {
            // No votes received, possibly because all clients left
            return;
        }

        // Find the promotion choice with the highest votes
        String winningPromotionPieceType = votes.entrySet()
                .stream()
                .max(Map.Entry.comparingByValue())
                .get()
                .getKey();

        // Get pawn position from any client's promotion data
        String pawnPosition = clientsVotes.values().stream()
                .map(data -> data.split(":", 3))
                .filter(parts -> parts.length == 3)
                .map(parts -> parts[0] + ":" + parts[1])
                .findFirst()
                .orElse(null);

        if (pawnPosition == null) {
            return; // Can't determine pawn position
        }

        // Send the winning promotion to all clients
        String promotionData = pawnPosition + ":" + winningPromotionPieceType;
        GameServer.broadcastRawMessageToAll(gameID, "PROMOTION_RESULT:" + promotionData);

        // Reset votes for the next turn
        votes.clear();
        clientsVotes.clear();

        // Remove this TeamPromotionVotes instance from the GameServer
        GameServer.removePromotionVotes(gameID, team);
    }

    public synchronized void removeClient(ClientHandler client) {
        if (clientsVotes.containsKey(client)) {
            String promotionData = clientsVotes.remove(client);
            String[] parts = promotionData.split(":");
            if (parts.length == 3) {
                String promotionPieceType = parts[2];
                votes.computeIfPresent(promotionPieceType, (k, v) -> v - 1 == 0 ? null : v - 1);
            }
        }
        totalPlayers--;

        // Check if all remaining players have voted
        if (clientsVotes.size() == totalPlayers && totalPlayers > 0) {
            determineWinningPromotion();
        }
    }

    public int getTotalPlayers() {
        return totalPlayers;
    }
}

