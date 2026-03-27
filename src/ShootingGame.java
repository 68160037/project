import javax.swing.*;
import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Random;

public class ShootingGame extends JPanel implements ActionListener, KeyListener {

    private final int WIDTH = 800;
    private final int HEIGHT = 600;
    private Timer gameLoop;
    private boolean isPlaying = false;
    private boolean isGameOver = false;

    private HashSet<Integer> pressedKeys = new HashSet<>();
    private Clip bgmClip;
    private BufferedImage bgImage;
    private int bgY = 0;

    // --- สถานะเกม ---
    private int score = 0, highScore = 0;
    private int health = 100, lives = 3;
    private int bombCount = 3;
    private int fireRateLevel = 0;
    private int invincibleTimer = 0;
    private int timeLeft = 60, level = 1;
    private int frameCounter = 0, shootCooldown = 0;

    private Player player;
    private ArrayList<Bullet> playerBullets = new ArrayList<>();
    private ArrayList<Bullet> enemyBullets = new ArrayList<>();
    private ArrayList<Enemy> enemies = new ArrayList<>();
    private ArrayList<Item> items = new ArrayList<>();
    private ArrayList<Explosion> explosions = new ArrayList<>();
    private Boss boss = null;

    public ShootingGame() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(this);

        try {
            File f = new File("background.jpg");
            if (!f.exists()) f = new File("src/background.jpg");
            if (f.exists()) bgImage = ImageIO.read(f);
        } catch (Exception e) { bgImage = null; }

        player = new Player(WIDTH / 2, HEIGHT - 70);
        gameLoop = new Timer(1000 / 60, this);
        gameLoop.start();

        new Timer(1000, e -> {
            if (isPlaying && !isGameOver) {
                timeLeft--;
                if (timeLeft <= 0) isGameOver = true;
            }
        }).start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        drawBackground(g2);
        if (!isPlaying) drawStartMenu(g2);
        else if (isGameOver) drawGameOver(g2);
        else drawGamePlay(g2);
    }

    private void drawBackground(Graphics2D g) {
        if (bgImage != null) {
            g.drawImage(bgImage, 0, bgY, WIDTH, HEIGHT, null);
            g.drawImage(bgImage, 0, bgY - HEIGHT, WIDTH, HEIGHT, null);
            if (isPlaying && !isGameOver) { bgY += 2; if (bgY >= HEIGHT) bgY = 0; }
        }
    }

    private void drawStartMenu(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 120));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(Color.WHITE); // เปลี่ยนตัวอักษรเป็นสีขาว
        drawCenteredString(g, "POLICE VS CRIMINALS", new Font("Arial", Font.BOLD, 45), HEIGHT / 2 - 60);
        drawCenteredString(g, "Press ENTER to Start", new Font("Arial", Font.PLAIN, 22), HEIGHT / 2 + 10);
        drawCenteredString(g, "B = Use BOMB | High Score: " + highScore, new Font("Arial", Font.ITALIC, 20), HEIGHT / 2 + 50);
    }

    private void drawGameOver(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(Color.WHITE); // เปลี่ยนตัวอักษรเป็นสีขาว
        drawCenteredString(g, "GAME OVER", new Font("Arial", Font.BOLD, 65), HEIGHT / 2 - 50);
        drawCenteredString(g, "Final Score: " + score, new Font("Arial", Font.BOLD, 30), HEIGHT / 2 + 25);
        if (score >= highScore && score > 0) {
            g.setColor(Color.YELLOW);
            drawCenteredString(g, "NEW HIGH SCORE!", new Font("Arial", Font.BOLD, 30), HEIGHT / 2 + 70);
        }
        g.setColor(Color.WHITE);
        drawCenteredString(g, "Press ENTER to Restart", new Font("Arial", Font.PLAIN, 20), HEIGHT / 2 + 130);
    }

    private void drawGamePlay(Graphics2D g) {
        if (invincibleTimer % 10 < 5) player.draw(g);
        for (Bullet b : playerBullets) b.draw(g, Color.YELLOW);
        for (Bullet b : enemyBullets) b.draw(g, Color.RED);
        for (Enemy e : enemies) e.draw(g);
        for (Item it : items) it.draw(g);
        for (Explosion ex : explosions) ex.draw(g);
        if (boss != null) boss.draw(g);

        g.setColor(Color.DARK_GRAY); g.fillRect(20, 20, 200, 15);
        g.setColor(health > 30 ? Color.GREEN : Color.RED); g.fillRect(20, 20, Math.max(0, health * 2), 15);
        g.setColor(Color.RED); for(int i=0; i<lives; i++) g.fillOval(20 + (i*25), 45, 15, 15);
        g.setColor(Color.CYAN); for(int i=0; i<bombCount; i++) g.fillRect(20 + (i*25), 70, 15, 15);

        g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 14));
        g.drawString("Score: " + score, 20, 110);
        g.drawString("Power: LV " + fireRateLevel, 20, 130);
        g.drawString("Time: " + timeLeft + "s", WIDTH - 100, 35);
    }

    private void drawCenteredString(Graphics g, String text, Font font, int y) {
        FontMetrics metrics = g.getFontMetrics(font);
        int x = (WIDTH - metrics.stringWidth(text)) / 2;
        g.setFont(font);
        g.drawString(text, x, y);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (isPlaying && !isGameOver) { handleInput(); update(); }
        repaint();
    }

    private void handleInput() {
        if (pressedKeys.contains(KeyEvent.VK_LEFT)) player.x -= 8;
        if (pressedKeys.contains(KeyEvent.VK_RIGHT)) player.x += 8;
        if (pressedKeys.contains(KeyEvent.VK_UP)) player.y -= 8;
        if (pressedKeys.contains(KeyEvent.VK_DOWN)) player.y += 8;
        if (pressedKeys.contains(KeyEvent.VK_B)) { useBomb(); pressedKeys.remove(KeyEvent.VK_B); }
        if (pressedKeys.contains(KeyEvent.VK_SPACE)) {
            if (shootCooldown <= 0) { shoot(); shootCooldown = Math.max(5, 12 - (fireRateLevel * 2)); }
        }
        if (shootCooldown > 0) shootCooldown--;
        player.x = Math.max(0, Math.min(WIDTH - player.w, player.x));
        player.y = Math.max(0, Math.min(HEIGHT - player.h, player.y));
    }

    private void useBomb() {
        if (bombCount > 0) {
            bombCount--; SoundManager.playSound("explosion.wav");
            for (Enemy en : enemies) { explosions.add(new Explosion(en.x, en.y)); score += 10; }
            enemies.clear(); enemyBullets.clear();
        }
    }

    private void shoot() {
        SoundManager.playSound("shoot.wav");
        if (player.hasSpreadShot) {
            playerBullets.add(new Bullet(player.x + 22, player.y, -3, -10));
            playerBullets.add(new Bullet(player.x + 22, player.y, 0, -10));
            playerBullets.add(new Bullet(player.x + 22, player.y, 3, -10));
        } else { playerBullets.add(new Bullet(player.x + 22, player.y, 0, -10)); }
    }

    private void update() {
        frameCounter++; player.update(); if (invincibleTimer > 0) invincibleTimer--;
        if (frameCounter % Math.max(20, (60 - (level * 4))) == 0) enemies.add(new Enemy(new Random().nextInt(WIDTH - 40), -40, 2 + level));

        // เกิดบอสทุกๆ 1,000 คะแนน
        if (score > 0 && score % 1000 == 0 && boss == null) {
            // เลือดบอสเริ่มต้น 150 และเพิ่มขึ้นตัวละ 100 ตาม Level
            boss = new Boss(WIDTH / 2 - 50, -100, 50 + (level * 100));
        }

        for (int i = 0; i < playerBullets.size(); i++) {
            Bullet b = playerBullets.get(i); b.update();
            boolean removed = false;

            for (int j = 0; j < enemies.size(); j++) {
                if (b.getBounds().intersects(enemies.get(j).getBounds())) {
                    score += 20; explosions.add(new Explosion(enemies.get(j).x, enemies.get(j).y));
                    int rnd = new Random().nextInt(100);
                    if (rnd > 92) items.add(new Item(enemies.get(j).x, enemies.get(j).y, "POWER"));
                    else if (rnd > 88) items.add(new Item(enemies.get(j).x, enemies.get(j).y, "SHIELD"));
                    else if (rnd > 84) items.add(new Item(enemies.get(j).x, enemies.get(j).y, "UPGRADE"));
                    enemies.remove(j); playerBullets.remove(i--); removed = true; break;
                }
            }
            if (removed) continue;

            if (boss != null && b.getBounds().intersects(boss.getBounds())) {
                boss.hp -= 5;
                explosions.add(new Explosion(b.x, b.y));
                playerBullets.remove(i--);
                if (boss.hp <= 0) {
                    SoundManager.playSound("explosion.wav");
                    score += 500; boss = null; level++; timeLeft += 30;
                }
                continue;
            }
            if (b.y < -20) playerBullets.remove(i--);
        }

        for (int i = 0; i < enemies.size(); i++) {
            Enemy en = enemies.get(i); en.update();
            if (new Random().nextInt(200) < 1 + (level / 2)) enemyBullets.add(new Bullet(en.x + 15, en.y + 30, 0, 5));
            if (en.y > HEIGHT) { enemies.remove(i--); takeDamage(10); }
            else if (player.getBounds().intersects(en.getBounds()) && invincibleTimer == 0) { takeDamage(20); enemies.remove(i--); }
        }

        for (int i = 0; i < enemyBullets.size(); i++) {
            Bullet b = enemyBullets.get(i); b.update();
            if (b.y > HEIGHT) enemyBullets.remove(i--);
            else if (player.getBounds().intersects(b.getBounds()) && invincibleTimer == 0) { takeDamage(5); enemyBullets.remove(i--); }
        }

        if (boss != null) {
            boss.update();
            if (frameCounter % 60 == 0) {
                enemyBullets.add(new Bullet(boss.x + 20, boss.y + 80, 0, 6));
                enemyBullets.add(new Bullet(boss.x + 100, boss.y + 80, 0, 6));
            }
        }

        for (Explosion ex : explosions) ex.update();
        explosions.removeIf(ex -> ex.life <= 0);
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i); it.update();
            if (player.getBounds().intersects(it.getBounds())) {
                if (it.type.equals("SHIELD")) player.hasShield = true;
                else if (it.type.equals("UPGRADE")) fireRateLevel = Math.min(3, fireRateLevel + 1);
                else { health = Math.min(100, health + 20); player.hasSpreadShot = true; player.powerUpTimer = 600; }
                items.remove(i--);
            }
        }
        if (score > highScore) highScore = score;
    }

    private void takeDamage(int damage) {
        if (player.hasShield) { player.hasShield = false; invincibleTimer = 60; return; }
        health -= damage;
        if (health <= 0) {
            lives--;
            if (lives > 0) { health = 100; bombCount = 3; invincibleTimer = 120; player.x = WIDTH / 2; player.y = HEIGHT - 70; }
            else isGameOver = true;
        }
    }

    // --- Entity Classes ---
    class Player {
        int x, y, w = 50, h = 50, powerUpTimer = 0;
        boolean hasSpreadShot = false, hasShield = false; BufferedImage img;
        public Player(int x, int y) { this.x = x; this.y = y; try { File f = new File("player.jpg"); if (!f.exists()) f = new File("src/player.jpg"); if (f.exists()) img = ImageIO.read(f); } catch (Exception e) {} }
        public void update() { if (powerUpTimer > 0) powerUpTimer--; else hasSpreadShot = false; }
        public void draw(Graphics2D g) { if (img != null) g.drawImage(img, x, y, w, h, null); else { g.setColor(Color.CYAN); g.fillRect(x, y, w, h); } if (hasShield) { g.setColor(Color.BLUE); g.drawOval(x-10, y-10, w+20, h+20); } }
        public Rectangle getBounds() { return new Rectangle(x, y, w, h); }
    }
    class Bullet { int x, y, dx, dy; public Bullet(int x, int y, int dx, int dy) { this.x = x; this.y = y; this.dx = dx; this.dy = dy; } public void update() { x += dx; y += dy; } public void draw(Graphics2D g, Color c) { g.setColor(c); g.fillOval(x, y, 8, 15); } public Rectangle getBounds() { return new Rectangle(x, y, 8, 15); } }
    class Enemy { int x, y, speed; BufferedImage img; public Enemy(int x, int y, int speed) { this.x = x; this.y = y; this.speed = speed; try { File f = new File("enemy.jpg"); if (!f.exists()) f = new File("src/enemy.jpg"); if (f.exists()) img = ImageIO.read(f); } catch (Exception e) {} } public void update() { y += speed; } public void draw(Graphics2D g) { if (img != null) g.drawImage(img, x, y, 40, 40, null); else { g.setColor(Color.RED); g.fillOval(x, y, 35, 35); } } public Rectangle getBounds() { return new Rectangle(x, y, 35, 35); } }

    class Boss {
        int x, y, hp, maxHp, dx = 3; BufferedImage img;
        public Boss(int x, int y, int hp) {
            this.x = x; this.y = y; this.hp = hp; this.maxHp = hp;
            try { File f = new File("boss.jpg"); if (!f.exists()) f = new File("src/boss.jpg"); if (f.exists()) img = ImageIO.read(f); } catch (Exception e) {}
        }
        public void update() { if (y < 50) y += 1; x += dx; if (x < 0 || x > WIDTH - 120) dx *= -1; }
        public void draw(Graphics2D g) {
            if (img != null) g.drawImage(img, x, y, 120, 80, null); else { g.setColor(Color.MAGENTA); g.fillRect(x, y, 120, 80); }
            g.setColor(Color.RED); g.fillRect(x, y-20, 120, 8);
            // แถบเลือดคำนวณตามสัดส่วนเลือดปัจจุบัน
            g.setColor(Color.GREEN); g.fillRect(x, y-20, (int)(120.0 * hp / maxHp), 8);
        }
        public Rectangle getBounds() { return new Rectangle(x, y, 120, 80); }
    }

    class Item { int x, y; String type; BufferedImage img; public Item(int x, int y, String type) { this.x = x; this.y = y; this.type = type; try { File f = new File("item.jpg"); if (!f.exists()) f = new File("src/item.jpg"); if (f.exists()) img = ImageIO.read(f); } catch (Exception e) {} } public void update() { y += 3; } public void draw(Graphics2D g) { if (img != null) g.drawImage(img, x, y, 30, 30, null); else { if (type.equals("SHIELD")) g.setColor(Color.BLUE); else if (type.equals("UPGRADE")) g.setColor(Color.YELLOW); else g.setColor(Color.GREEN); g.fillOval(x, y, 25, 25); } } public Rectangle getBounds() { return new Rectangle(x, y, 25, 25); } }
    class Explosion { int x, y, life = 20; public Explosion(int x, int y) { this.x = x; this.y = y; } public void update() { life--; } public void draw(Graphics2D g) { g.setColor(new Color(255, 100, 0, Math.max(0, life * 12))); g.fillOval(x - (20-life), y - (20-life), (20-life)*4, (20-life)*4); } }

    static class SoundManager {
        public static void playSound(String path) { try { File f = new File(path); if (!f.exists()) f = new File("src/" + path); if (f.exists()) { AudioInputStream ais = AudioSystem.getAudioInputStream(f.getAbsoluteFile()); Clip clip = AudioSystem.getClip(); clip.open(ais); ((FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN)).setValue(-25.0f); clip.start(); } } catch (Exception e) {} }
        public static Clip playLoop(String path) { try { File f = new File(path); if (!f.exists()) f = new File("src/" + path); if (f.exists()) { AudioInputStream ais = AudioSystem.getAudioInputStream(f.getAbsoluteFile()); Clip clip = AudioSystem.getClip(); clip.open(ais); ((FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN)).setValue(-10.0f); clip.loop(Clip.LOOP_CONTINUOUSLY); return clip; } } catch (Exception e) {} return null; }
    }

    @Override public void keyPressed(KeyEvent e) { if (e.getKeyCode() == KeyEvent.VK_ENTER) { if (!isPlaying || isGameOver) resetGame(); } pressedKeys.add(e.getKeyCode()); }
    @Override public void keyReleased(KeyEvent e) { pressedKeys.remove(e.getKeyCode()); }
    @Override public void keyTyped(KeyEvent e) {}

    private void resetGame() {
        score = 0; health = 100; lives = 3; timeLeft = 60; level = 1; bombCount = 3; fireRateLevel = 0;
        enemies.clear(); playerBullets.clear(); enemyBullets.clear(); items.clear(); explosions.clear(); boss = null;
        isPlaying = true; isGameOver = false; pressedKeys.clear(); player.x = WIDTH / 2; player.y = HEIGHT - 70; player.hasShield = false;
        if (bgmClip != null) bgmClip.stop(); bgmClip = SoundManager.playLoop("bgm.wav");
    }

    public static void main(String[] args) {
        JFrame frame = new JFrame("POLICE VS CRIMINALS"); frame.add(new ShootingGame()); frame.pack();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); frame.setLocationRelativeTo(null); frame.setVisible(true);
    }
}