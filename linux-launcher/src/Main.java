package toolrise.linux;

import java.awt.GraphicsEnvironment;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public final class Main {
    private static final String USAGE = "Usage: --list | --install|--launch VERSION [PROFILE [native|flatpak]]";

    public static void main(String[] args) throws Exception {
        try {
            run(args);
        } catch (IllegalArgumentException | java.io.IOException error) {
            System.err.println("ToolLauncher: " + error.getMessage());
            System.exit(1);
        }
    }

    static void run(String[] args) throws Exception {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            System.out.println(USAGE);
            return;
        }
        var clients = Client.read();
        if (args.length == 1 && args[0].equals("--list")) {
            for (var c : clients) System.out.println(c.game() + "  Fabric " + c.loader() + "  Java " + c.java());
            return;
        }
        if (args.length >= 2 && args.length <= 4 && (args[0].equals("--install") || args[0].equals("--launch"))) {
            var client = clients.stream().filter(c -> c.game().equals(args[1])).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown Minecraft version. Use --list."));
            int mode = args.length < 4 ? 0 : switch (args[3]) {
                case "native" -> 1;
                case "flatpak" -> 2;
                default -> throw new IllegalArgumentException("Expected native or flatpak");
            };
            var prism = Prism.detect(mode);
            var path = Profiles.install(prism.instances(), client, args.length > 2 ? args[2] : "main");
            System.out.println(path);
            if (args[0].equals("--launch")) prism.start(path.getFileName().toString());
            return;
        }
        if (args.length != 0 || GraphicsEnvironment.isHeadless())
            throw new IllegalArgumentException(USAGE);
        var art = new Artwork();
        SwingUtilities.invokeLater(() -> {
            var frame = new JFrame("ToolLauncher");
            frame.setIconImage(art.icon);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new Dashboard(clients, art));
            frame.pack();
            frame.setResizable(false);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
