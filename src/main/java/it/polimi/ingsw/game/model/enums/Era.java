package it.polimi.ingsw.game.model.enums;

public enum Era {
    I(1), II(2), III(3), X(4);
    private final int number;

    Era(int number) {
        this.number = number;
    }

    public int toNumber() {
        return number;
    }
    public boolean requiresBuildingUpdate() {
        return this == II || this == III;
    }
    public boolean isInitiallyVisible() {
        return this == I;
    }
}
