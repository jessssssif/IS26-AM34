package it.polimi.ingsw.legacy.socket.client;

/**
 * INTERFACCIA PER L'INVIO DI COMANDI DAL CLIENT --> SERVER
 *
 * Definisce i metodi che il clieny può chiamate per inviare comandi al server
 * Il client usa questa interfaccia per comunicare con il Server.
 * Il server implementa questa interfaccia tramite SocketClientHandler
 *
 * pickCard () --> comando per pescare una carta
 * placeTotem () --> comando per posizionare il totem
 * endTurn () --> comando per terminare il turno
 * chooseColor () --> comando per scegliere il colore.
 *
 */


public interface VirtualServerSocket {

    void chooseColor (String nickname, String color);

    void placeTotem(String nickname , int tileIndex);

    void pickCard (String nickname, String cardName, String cardType, boolean FromUpperRow);

    void extraCardPick (String nickname, String cardName, String cardType);

    void endTurn (String nickname);

    void startGame(String nickname, int playerCount);



}
