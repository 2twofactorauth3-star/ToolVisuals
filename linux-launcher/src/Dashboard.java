package toolrise.linux;

import java.awt.*;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicComboBoxUI;

final class Dashboard extends JPanel {
    private final Artwork art;
    private final List<Client> clients;
    private final JComboBox<String> versions;
    private final JComboBox<String> backend = new JComboBox<>();
    private final JTextField profile = new JTextField("main");
    private final JLabel game = new JLabel("Minecraft");
    private final JLabel name = new JLabel();
    private final JLabel status = new JLabel();
    private final JLabel notice = new JLabel();
    private final JButton language;
    private final JButton install;
    private final JButton play;
    private final JButton prism;
    private boolean ru = Locale.getDefault().getLanguage().equals("ru");

    Dashboard(List<Client> clients, Artwork art) {
        this.clients = clients;
        this.art = art;
        setLayout(null);
        setPreferredSize(new Dimension(860, 534));
        setBackground(new Color(0xf6f5fc));
        versions = new JComboBox<>(clients.stream().map(Client::game).toArray(String[]::new));
        versions.addActionListener(e -> repaint());
        var border = new CompoundBorder(new LineBorder(Artwork.MIST, 2, true), new EmptyBorder(0, 9, 0, 9));
        profile.setBorder(border);
        profile.setToolTipText("A–Z, a–z, 0–9, _ , -   (1–28)");
        field(game, 44, 282, 200, 21);
        field(versions, 44, 309, 228, 40);
        field(name, 294, 282, 200, 21);
        field(profile, 294, 309, 228, 40);
        field(new JLabel("Prism Launcher"), 544, 282, 270, 21);
        field(backend, 544, 309, 272, 40);
        field(status, 44, 361, 772, 34);
        field(notice, 27, 496, 817, 28);
        notice.setFont(art.font(10, false));
        language = art.button(this, 750, 14, 88, 39, false, this::toggle);
        prism = art.button(this, 555, 14, 184, 39, false, () -> run(0));
        install = art.button(this, 44, 412, 310, 54, false, () -> run(1));
        play = art.button(this, 368, 412, 448, 54, true, () -> run(2));
        refresh();
    }

    private void field(JComponent item, int x, int y, int w, int h) {
        item.setFont(art.font(item instanceof JLabel ? 12 : 14, false));
        item.setForeground(item instanceof JLabel ? Artwork.MUTED : Artwork.INK);
        item.setBackground(Color.WHITE);
        if (item instanceof JComboBox<?> box) {
            box.setUI(new BasicComboBoxUI() {
                @Override protected JButton createArrowButton() {
                    var arrow = new JButton() {
                        @Override protected void paintComponent(Graphics context) {
                            var g = (Graphics2D)context.create();
                            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                            g.setColor(isEnabled() ? Artwork.PURPLE : Artwork.MUTED);
                            g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                            int x = getWidth() / 2;
                            int y = getHeight() / 2;
                            g.drawPolyline(new int[]{x - 5, x, x + 5}, new int[]{y - 2, y + 3, y - 2}, 3);
                            g.dispose();
                        }
                    };
                    arrow.setBorder(null);
                    arrow.setContentAreaFilled(false);
                    return arrow;
                }
            });
            box.setBorder(new CompoundBorder(new LineBorder(Artwork.MIST, 2, true), new EmptyBorder(0, 8, 0, 0)));
        }
        item.setBounds(x, y, w, h);
        add(item);
    }

    private String tr(String rus, String eng) {
        return ru ? rus : eng;
    }

    private void toggle() {
        ru = !ru;
        refresh();
    }

    private void refresh() {
        name.setText(tr("Профиль", "Profile"));
        language.setText(ru ? "EN" : "RU");
        prism.setText(tr("Открыть Prism", "Open Prism"));
        install.setText(tr("Только установить", "Install only"));
        play.setText(tr("Играть", "Play"));
        int choice = Math.max(0, backend.getSelectedIndex());
        backend.setModel(new DefaultComboBoxModel<>(new String[]{tr("Авто", "Auto"), tr("Системный", "Native"), "Flatpak"}));
        backend.setSelectedIndex(choice);
        notice.setText(tr("Неофициальный лаунчер Minecraft. Не связан с Mojang или Microsoft.",
                "Unofficial Minecraft launcher. Not affiliated with Mojang or Microsoft."));
        status.setText(tr("Для первого запуска войдите в Prism Launcher и выберите аккаунт.",
                "Before the first launch, sign in and select an account in Prism Launcher."));
    }

    private Client selected() {
        return clients.get(versions.getSelectedIndex());
    }

    private void run(int action) {
        int mode = backend.getSelectedIndex();
        String key = profile.getText().strip();
        var client = selected();
        for (var item : getComponents()) item.setEnabled(false);
        status.setEnabled(true);
        status.setText(action == 0 ? tr("Открываем Prism…", "Opening Prism…")
                : tr("Проверяем сборку и профиль…", "Checking client and profile…"));
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                Prism p = Prism.detect(mode);
                String id = null;
                if (action > 0) id = Profiles.install(p.instances(), client, key).getFileName().toString();
                if (action == 1) return tr("Установлен профиль ", "Installed profile ") + id;
                p.start(id);
                return action == 0 ? tr("Prism открыт.", "Prism opened.")
                        : tr("Запуск передан в Prism. Проверьте его окно.", "Launch requested. Check the Prism window.");
            }

            @Override protected void done() {
                for (var item : getComponents()) item.setEnabled(true);
                try {
                    status.setText(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    status.setText(tr("Проверьте установку Prism, имя профиля и права на папку.",
                            "Check Prism installation, profile name and folder permissions."));
                    var detail = new JTextArea(error.getCause().getMessage(), 4, 48);
                    detail.setLineWrap(true);
                    detail.setEditable(false);
                    JOptionPane.showMessageDialog(Dashboard.this, new JScrollPane(detail), "ToolLauncher", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    @Override protected void paintChildren(Graphics context) {
        var g = (Graphics2D)context.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        super.paintChildren(g);
        g.dispose();
    }

    @Override protected void paintComponent(Graphics context) {
        super.paintComponent(context);
        art.draw(context, selected());
    }
}
