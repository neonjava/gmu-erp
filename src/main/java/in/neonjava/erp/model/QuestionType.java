package in.neonjava.erp.model;

public enum QuestionType {
    MCQ("Multiple choice"), FILL("Fill in the blank"), MATCH("Match the following"), SHORT("One-mark question");

    private final String label;
    QuestionType(String label) { this.label = label; }
    public String getLabel() { return label; }
}
