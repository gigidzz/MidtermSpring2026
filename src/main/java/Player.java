import java.util.ArrayList;

public class Player {
    String name;
    boolean human;
    ArrayList<String> hand;
    /** True once this player has validly called "UNO" while holding one card. */
    boolean calledUno;

    Player(String name, boolean human) {
        this.name = name;
        this.human = human;
        this.hand = new ArrayList<String>();
        this.calledUno = false;
    }
}
