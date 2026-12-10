package in.neonjava.erp.service;

import java.util.ArrayList;
import java.util.List;

/** What the faculty fills in to make a quiz: five questions of each of four kinds. Each list holds five entries. */
public class QuizForm {

    public static final int EACH = 5;

    private String title = "";
    private List<String> mcqQ = blanks(), mcqA = blanks(), mcqB = blanks(), mcqC = blanks(), mcqD = blanks();
    private List<String> mcqCorrect = new ArrayList<>(List.of("A", "A", "A", "A", "A"));
    private List<String> fillQ = blanks(), fillA = blanks();
    private List<String> matchLeft = blanks(), matchRight = blanks();
    private List<String> shortQ = blanks(), shortA = blanks();

    private static List<String> blanks() {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < EACH; i++) l.add("");
        return l;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<String> getMcqQ() { return mcqQ; }
    public void setMcqQ(List<String> v) { this.mcqQ = v; }
    public List<String> getMcqA() { return mcqA; }
    public void setMcqA(List<String> v) { this.mcqA = v; }
    public List<String> getMcqB() { return mcqB; }
    public void setMcqB(List<String> v) { this.mcqB = v; }
    public List<String> getMcqC() { return mcqC; }
    public void setMcqC(List<String> v) { this.mcqC = v; }
    public List<String> getMcqD() { return mcqD; }
    public void setMcqD(List<String> v) { this.mcqD = v; }
    public List<String> getMcqCorrect() { return mcqCorrect; }
    public void setMcqCorrect(List<String> v) { this.mcqCorrect = v; }
    public List<String> getFillQ() { return fillQ; }
    public void setFillQ(List<String> v) { this.fillQ = v; }
    public List<String> getFillA() { return fillA; }
    public void setFillA(List<String> v) { this.fillA = v; }
    public List<String> getMatchLeft() { return matchLeft; }
    public void setMatchLeft(List<String> v) { this.matchLeft = v; }
    public List<String> getMatchRight() { return matchRight; }
    public void setMatchRight(List<String> v) { this.matchRight = v; }
    public List<String> getShortQ() { return shortQ; }
    public void setShortQ(List<String> v) { this.shortQ = v; }
    public List<String> getShortA() { return shortA; }
    public void setShortA(List<String> v) { this.shortA = v; }
}
