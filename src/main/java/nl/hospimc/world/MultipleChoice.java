package nl.hospimc.world;

import net.minecraft.util.RandomSource;

import java.util.List;

/** One question of the exam at the UHasselt, with its answers in the order they are on the board. Also what De Giscorrectie asks in the middle of a fight. */
record MultipleChoice(String text, List<String> answers, int right) {
    /** The right answer comes first. */
    private static final String[][] QUESTIONS = {
            {"What is a normal resting heart rate for an adult?", "60 to 100", "6 to 10", "300 to 400", "Not today"},
            {"Which hormone lowers blood glucose?", "Insulin", "Glucagon", "Cortisol", "Adrenaline"},
            {"How many chambers does the heart have?", "Four", "Three", "Seven", "One, and it's cold"},
            {"Which organ makes bile?", "Liver", "Gallbladder", "Spleen", "Stomach"},
            {"Which nerve moves the diaphragm?", "Phrenic", "Sciatic", "Optic", "Ulnar"},
            {"Where do you find the loop of Henle?", "Kidney", "Lung", "Brain", "On the E313"},
            {"Which vitamin is missing in scurvy?", "C", "D", "K", "B12"},
            {"What is the longest bone in the body?", "Femur", "Tibia", "Humerus", "Clavicle"},
            {"What is the normal pH of arterial blood?", "7.4", "6.4", "8.4", "1.4"},
            {"Which red cells can go to almost anyone?", "O negative", "AB positive", "A positive", "B negative"},
            {"Where is the scaphoid bone?", "Wrist", "Ankle", "Skull", "Cafeteria"},
            {"What is the antidote for paracetamol?", "Acetylcysteine", "Naloxone", "Flumazenil", "More paracetamol"},
            {"What reverses an opioid overdose?", "Naloxone", "Morphine", "Atropine", "Coffee"},
            {"How many pairs of cranial nerves are there?", "12", "10", "31", "206"},
            {"Which valve lies between left atrium and left ventricle?", "Mitral", "Tricuspid", "Aortic", "Pulmonary"},
            {"Which cells make insulin?", "Beta cells", "Alpha cells", "Red blood cells", "Neurons"},
            {"Which building of the campus is made of brick?", "Gebouw E", "Gebouw D", "The parking", "The bus"}};

    static final int COUNT = QUESTIONS.length;

    static MultipleChoice ask(int index, RandomSource r) {
        String[] q = QUESTIONS[index];
        List<String> answers = Site.shuffled(List.of(q).subList(1, q.length), r);
        return new MultipleChoice(q[0], answers, answers.indexOf(q[1]));
    }

    static char letter(int answer) { return (char) ('A' + answer); }

    /** The question with all its answers on one line, for the chat. */
    String line() {
        StringBuilder s = new StringBuilder("📝 " + text);
        for (int i = 0; i < answers.size(); i++) s.append("  ").append(letter(i)).append(") ").append(answers.get(i));
        return s.toString();
    }

    String rightAnswer() { return letter(right) + ", " + answers.get(right); }
}
