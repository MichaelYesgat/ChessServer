module com.chess.chessserver {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.chess.democracy.edition.server to javafx.fxml;
    exports com.chess.democracy.edition.server;
}