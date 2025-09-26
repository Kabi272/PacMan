import java.awt.*;
import java.awt.event.*;
import java.util.HashSet;
import java.util.Random;
import java.util.prefs.Preferences; // persist High Score
import javax.swing.*;

public class PacMan extends JPanel implements ActionListener, KeyListener {

    // ====== GAME BOARD SETTINGS ======
    private int rowCount = 21;
    private int colCount = 19;
    private int tileSize = 32;
    private int boardWidth = colCount * tileSize;
    private int boardHeight = rowCount * tileSize;

    // Turning tolerance: small but forgiving so "crack" turns feel smooth
    private static final int NEAR_CENTER_TOL = 6;

    // ====== IMAGES ======
    private Image wallImage;
    private Image blueGhostImage;
    private Image orangeGhostImage;
    private Image pinkGhostImage;
    private Image redGhostImage;

    private Image pacmanUpImage;
    private Image pacmanDownImage;
    private Image pacmanLeftImage;
    private Image pacmanRightImage;

    // X = wall, O = skip, P = pac man, ' ' = food
    // Ghosts: b = blue, o = orange, p = pink, r = red
    private String[] tileMap = {
            "XXXXXXXXXXXXXXXXXXX",
            "X        X        X",
            "X XX XXX X XXX XX X",
            "X                 X",
            "X XX X XXXXX X XX X",
            "X    X       X    X",
            "XXXX XXXX XXXX XXXX",
            "OOOX X       X XOOO",
            "XXXX X XXrXX X XXXX",
            "O       bpo       O",  // row index 9 (0-based): the tunnel row
            "XXXX X XXXXX X XXXX",
            "OOOX X       X XOOO",
            "XXXX X XXXXX X XXXX",
            "X        X        X",
            "X XX XXX X XXX XX X",
            "X  X     P     X  X",
            "XX X X XXXXX X X XX",
            "X    X   X   X    X",
            "X XXXXXX X XXXXXX X",
            "X                 X",
            "XXXXXXXXXXXXXXXXXXX"
    };

    // ====== ENTITIES ======
    HashSet<Block> walls;
    HashSet<Block> foods;
    HashSet<Block> ghosts;
    Block pacman;

    // ====== LOOP / STATE ======
    Timer gameLoop;
    char[] direction = {'U', 'D', 'L', 'R'};
    Random random = new Random();
    int score = 0;
    int lives = 3;
    boolean gameOver = false;

    // ====== HIGH SCORE (persistent) ======
    Preferences prefs = Preferences.userNodeForPackage(PacMan.class);
    int highScore = prefs.getInt("highScore", 0);

    // ====== BLOCK / ACTOR ======
    class Block {
        int x;
        int y;
        int width;
        int height;
        Image image;
        int startX;
        int startY;
        char direction = 'U'; // U, D, L, R
        int speedX = 0;
        int speedY = 0;

        char queuedDirection = 0; // Pac-Man only: store desired turn for smooth “crack” turns

        Block(Image image, int x, int y, int width, int height) {
            this.image = image;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.startX = x;
            this.startY = y;
        }

        // Set direction + speed; movement happens in the iterative move() step.
        void updateDirection(char direction) {
            this.direction = direction;
            updateSpeed();
        }

        void queueDirection(char dir) { // used by Pac-Man controls
            this.queuedDirection = dir;
        }

        void updateSpeed() {
            if (this.direction == 'U') {
                this.speedX = 0; this.speedY = -tileSize / 4;
            } else if (this.direction == 'D'){
                this.speedX = 0; this.speedY =  tileSize / 4;
            } else if (this.direction == 'L'){
                this.speedX = -tileSize / 4; this.speedY = 0;
            } else if (this.direction == 'R'){
                this.speedX =  tileSize / 4; this.speedY = 0;
            }
        }

        void reset() {
            this.x = this.startX;
            this.y = this.startY;
            this.queuedDirection = 0; // clear queued turn on reset
        }
    }

    public PacMan() {
        setPreferredSize(new Dimension(boardWidth, boardHeight));
        setBackground(Color.BLACK);
        addKeyListener(this);
        setFocusable(true);

        // ====== LOAD IMAGES ======
        wallImage = new ImageIcon(getClass().getResource("./wall.png")).getImage();
        blueGhostImage = new ImageIcon(getClass().getResource("./blueGhost.png")).getImage();
        orangeGhostImage = new ImageIcon(getClass().getResource("./orangeGhost.png")).getImage();
        pinkGhostImage = new ImageIcon(getClass().getResource("./pinkGhost.png")).getImage();
        redGhostImage = new ImageIcon(getClass().getResource("./redGhost.png")).getImage();

        pacmanUpImage = new ImageIcon(getClass().getResource("./pacmanUp.png")).getImage();
        pacmanDownImage = new ImageIcon(getClass().getResource("./pacmanDown.png")).getImage();
        pacmanLeftImage = new ImageIcon(getClass().getResource("./pacmanLeft.png")).getImage();
        pacmanRightImage = new ImageIcon(getClass().getResource("./pacmanRight.png")).getImage();

        Map();

        // Initialize ghosts with a starting direction (no immediate move—movement happens in move()).
        for (Block ghost : ghosts) {
            char newDirection = direction[random.nextInt(4)];
            ghost.updateDirection(newDirection);
        }

        // TIMER drives the iterative loop: update -> draw -> repeat
        gameLoop = new Timer(50, this); // ~20 FPS
        gameLoop.start();

        requestFocusInWindow();
    }

    // Build entities from tileMap
    public void Map() {
        walls = new HashSet<>();
        foods = new HashSet<>();
        ghosts = new HashSet<>();

        for (int r = 0; r < rowCount; r++) {
            for (int c = 0; c < colCount; c++) {
                String row = tileMap[r];
                char ch = row.charAt(c);

                int x = c * tileSize;
                int y = r * tileSize;

                if (ch == 'X') {
                    walls.add(new Block(wallImage, x, y, tileSize, tileSize));
                } else if (ch == 'b') {
                    ghosts.add(new Block(blueGhostImage, x, y, tileSize, tileSize));
                } else if (ch == 'o') {
                    ghosts.add(new Block(orangeGhostImage, x, y, tileSize, tileSize));
                } else if (ch == 'p') {
                    ghosts.add(new Block(pinkGhostImage, x, y, tileSize, tileSize));
                } else if (ch == 'r') {
                    ghosts.add(new Block(redGhostImage, x, y, tileSize, tileSize));
                } else if (ch == 'P') {
                    pacman = new Block(pacmanRightImage, x, y, tileSize, tileSize);
                    pacman.updateDirection('R'); // face right initially
                } else if (ch == ' ') {
                    foods.add(new Block(null, x + 14, y + 14, 4, 4));
                }
            }
        }
    }

    @Override
    public void paint(Graphics g) {
        super.paint(g);
        draw(g);
    }

    // Draw everything (iterative rendering after each update)
    public void draw(Graphics g) {
        g.drawImage(pacman.image, pacman.x, pacman.y, pacman.width, pacman.height, null);

        for (Block ghost : ghosts) {
            g.drawImage(ghost.image, ghost.x, ghost.y, ghost.width, ghost.height, null);
        }

        for (Block wall : walls) {
            g.drawImage(wall.image, wall.x, wall.y, wall.width, wall.height, null);
        }

        g.setColor(Color.WHITE);
        for (Block food : foods) {
            g.fillRect(food.x, food.y, food.width, food.height);
        }

        // HUD with High Score
        g.setFont(new Font("Arial", Font.PLAIN, 18));
        if (gameOver) {
            g.drawString("GAME OVER  Score: " + score + "  High: " + highScore, tileSize / 2, tileSize / 2);
        } else {
            g.drawString("x" + lives + "  Score: " + score + "  High: " + highScore, tileSize / 2, tileSize / 2);
        }
    }

    // ====== HELPERS FOR SMOOTH TURNS & TUNNEL ======

    private int centerX(Block b) { return b.x + b.width / 2; }
    private int centerY(Block b) { return b.y + b.height / 2; }
    private int gridCol(Block b) { return centerX(b) / tileSize; }
    private int gridRow(Block b) { return centerY(b) / tileSize; }

    private boolean nearGridCenterX(Block b) {
        int col = gridCol(b);
        int target = col * tileSize + tileSize / 2;
        return Math.abs(centerX(b) - target) <= NEAR_CENTER_TOL;
    }

    private boolean nearGridCenterY(Block b) {
        int row = gridRow(b);
        int target = row * tileSize + tileSize / 2;
        return Math.abs(centerY(b) - target) <= NEAR_CENTER_TOL;
    }

    // Predict whether a single step in dir would collide with a wall.
    private boolean canStep(Block b, char dir) {
        int stepX = 0, stepY = 0;
        int step = tileSize / 4; // speed per tick
        if (dir == 'U') stepY = -step;
        else if (dir == 'D') stepY = step;
        else if (dir == 'L') stepX = -step;
        else if (dir == 'R') stepX = step;

        Rectangle next = new Rectangle(b.x + stepX, b.y + stepY, b.width, b.height);
        for (Block w : walls) {
            if (next.intersects(new Rectangle(w.x, w.y, w.width, w.height))) return false;
        }
        return true;
    }

    // Turn only when aligned on the perpendicular axis AND the next step is free.
    private boolean canTurnNow(Block b, char dir) {
        if (dir == 'U' || dir == 'D') {
            if (!nearGridCenterX(b))
                return false;
        } else {
            if (!nearGridCenterY(b))
                return false;
        }
        return canStep(b, dir);
    }

    // Snap gently to lane centers so tiny offsets don’t block valid turns.
    private void snapToLane(Block b) {
        if (b.direction == 'L' || b.direction == 'R') {
            int row = gridRow(b);
            int targetY = row * tileSize + (tileSize - b.height) / 2;
            if (Math.abs(b.y - targetY) <= 2) b.y = targetY;
        } else if (b.direction == 'U' || b.direction == 'D') {
            int col = gridCol(b);
            int targetX = col * tileSize + (tileSize - b.width) / 2;
            if (Math.abs(b.x - targetX) <= 2) b.x = targetX;
        }
    }

    // HARD snap to the exact center of the current tile (anti-stuck bailout)
    private void hardSnapToGridCenter(Block b) {
        int col = gridCol(b), row = gridRow(b);
        b.x = col * tileSize + (tileSize - b.width) / 2;
        b.y = row * tileSize + (tileSize - b.height) / 2;
    }

    private char opposite(char d) { return d == 'U' ? 'D' : d == 'D' ? 'U' : d == 'L' ? 'R' : 'L'; }

    // List valid directions from the current position (helper for ghost AI)
    private java.util.ArrayList<Character> validDirs(Block g) {
        java.util.ArrayList<Character> opts = new java.util.ArrayList<>();
        for (char d : new char[]{'U','D','L','R'}) if (canStep(g, d)) opts.add(d);
        return opts;
    }

    // For ghosts: pick a valid direction (prefer not to reverse). Bail out of sticky states by snapping and retrying.
    private char randomValidDir(Block g) {
        java.util.ArrayList<Character> options = validDirs(g);
        if (options.isEmpty()) {
            // Anti-stuck: hard snap to tile center, then recompute options
            hardSnapToGridCenter(g);
            options = validDirs(g);
            if (options.isEmpty()) return opposite(g.direction); // worst-case fallback
        }
        java.util.ArrayList<Character> filtered = new java.util.ArrayList<>();
        for (char d : options) if (d != opposite(g.direction)) filtered.add(d);
        java.util.ArrayList<Character> pool = filtered.isEmpty() ? options : filtered;
        return pool.get(random.nextInt(pool.size()));
    }

    // Intersection heuristic: must be near center and have at least 3 open directions
    private boolean isIntersection(Block b) {
        if (!(nearGridCenterX(b) && nearGridCenterY(b))) return false;
        int open = 0;
        for (char d : new char[]{'U','D','L','R'}) if (canStep(b, d)) open++;
        return open >= 3;
    }

    // ====== TUNNEL WRAP (ROW 9) with center placement ======
    // IMPORTANT: When wrapping, place actor EXACTLY at the tile center on the opposite edge,
    // then (for ghosts) immediately re-pick a direction if the current one is blocked.
    private void applyTunnelIfRow9(Block b, boolean isGhost) {
        if (gridRow(b) == 9) { // tunnel only on row 9 (0-based)
            int rowCenterY = 9 * tileSize + (tileSize - b.height) / 2; // exact row center
            if (b.x + b.width < 0) {
                // Exited left -> appear on rightmost column, centered
                int col = colCount - 1;
                b.x = col * tileSize + (tileSize - b.width) / 2;
                b.y = rowCenterY; // force exact row alignment for immediate vertical turns
            } else if (b.x > boardWidth - 1) {
                // Exited right -> appear on leftmost column, centered
                int col = 0;
                b.x = col * tileSize + (tileSize - b.width) / 2;
                b.y = rowCenterY;
            }
            // Nudge to lane and, if ghost, unblock by choosing a new direction if needed
            snapToLane(b);
            if (isGhost && !canStep(b, b.direction)) {
                b.updateDirection(randomValidDir(b)); // re-pick instantly if wrapped into a blocked heading
            }
        }
    }

    private void updatePacmanImage() {
        if (pacman.direction == 'U') pacman.image = pacmanUpImage;
        else if (pacman.direction == 'D') pacman.image = pacmanDownImage;
        else if (pacman.direction == 'L') pacman.image = pacmanLeftImage;
        else if (pacman.direction == 'R') pacman.image = pacmanRightImage;
    }

    // ====== ITERATIVE GAME LOOP ======
    // Each timer tick:
    // 1) Try queued turn (Pac-Man) when legal -> smooth “crack” turning
    // 2) Move Pac-Man one step if open; apply tunnel wrap on row 9
    // 3) For each ghost: align; if blocked OR at intersection, choose a valid dir; move; apply tunnel
    // 4) Resolve Pac-Man vs ghost collisions
    // 5) Eat pellets; update score & persisted high score
    // 6) If level cleared, rebuild map and reset positions
    public void move() {

        // (1) Pac-Man queued turn at the first legal moment
        if (pacman.queuedDirection != 0 && canTurnNow(pacman, pacman.queuedDirection)) {
            pacman.updateDirection(pacman.queuedDirection);
            pacman.queuedDirection = 0;
            updatePacmanImage();
        }

        // Keep aligned to lane centers
        snapToLane(pacman);

        // (2) Pac-Man step
        if (canStep(pacman, pacman.direction)) {
            pacman.x += pacman.speedX;
            pacman.y += pacman.speedY;
        }

        // Pac-Man tunnel wrap (row 9)
        applyTunnelIfRow9(pacman, false);

        // (3) Ghost movement (now with the same “centered wrap” + anti-stuck handling)
        for (Block ghost : ghosts) {
            snapToLane(ghost);

            // If blocked or at an intersection, pick a new valid direction (prefer not to reverse)
            if (!canStep(ghost, ghost.direction) || isIntersection(ghost)) {
                ghost.updateDirection(randomValidDir(ghost));
            }

            if (canStep(ghost, ghost.direction)) {
                ghost.x += ghost.speedX;
                ghost.y += ghost.speedY;
            } else {
                // Extra safety: hard snap & retry a new dir to break any rare jam
                hardSnapToGridCenter(ghost);
                ghost.updateDirection(randomValidDir(ghost));
            }

            // Ghost tunnel wrap (row 9) + immediate re-pick if heading is blocked after wrap
            applyTunnelIfRow9(ghost, true);

            // (4) Ghost hits Pac-Man
            if (collision(pacman, ghost)) {
                lives -= 1;
                if (lives <= 0) {
                    gameOver = true;
                    if (score > highScore) {
                        highScore = score;
                        prefs.putInt("highScore", highScore);
                    }
                }
                resetPositions();
                return; // end tick early
            }
        }

        // (5) Pellets
        Block foodEaten = null;
        for (Block food : foods) {
            if (collision(pacman, food)) {
                foodEaten = food;
                score += 10;
                if (score > highScore) {
                    highScore = score;
                    prefs.putInt("highScore", highScore);
                }
                break;
            }
        }
        if (foodEaten != null) foods.remove(foodEaten);

        // (6) Level cleared
        if (foods.isEmpty()) {
            Map();
            resetPositions();
        }
    }

    public boolean collision(Block a, Block b) {
        return a.x < b.x + b.width &&
                a.x + a.width > b.x &&
                a.y < b.y + b.height &&
                a.y + a.height > b.y;
    }

    public void resetPositions() {
        pacman.reset();
        pacman.speedX = 0;
        pacman.speedY = 0;
        updatePacmanImage();
        for (Block ghost : ghosts) {
            ghost.reset();
            char newDirection = direction[random.nextInt(4)];
            ghost.updateDirection(newDirection);
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        // TIMER TICK: iterate game state (update -> draw)
        move();      // iterative update step
        repaint();   // iterative render step
        if (gameOver) {
            gameLoop.stop();
        }
    }

    @Override
    public void keyTyped(KeyEvent e) {}

    // Use keyPressed to queue turns immediately;
    // the iterative move() applies them when legal (centered & open).
    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_UP) {
            pacman.queueDirection('U');
        } else if (e.getKeyCode() == KeyEvent.VK_DOWN) {
            pacman.queueDirection('D');
        } else if (e.getKeyCode() == KeyEvent.VK_LEFT) {
            pacman.queueDirection('L');
        } else if (e.getKeyCode() == KeyEvent.VK_RIGHT) {
            pacman.queueDirection('R');
        }
    }

    // Quick restart on Game Over
    @Override
    public void keyReleased(KeyEvent e) {
        if (gameOver) {
            Map();
            resetPositions();
            lives = 3;
            score = 0;
            gameOver = false;
            gameLoop.start();
        }
    }
}
