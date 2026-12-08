package veterinaria.vista.menu;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.UIManager;

/**
 * Resalta el submenú activo y la interacción con el mouse.
 * Consulta la paleta de FlatLaf al pintar para respetar los temas existentes.
 */
public final class MenuHoverButton extends JButton {

    public MenuHoverButton(String text) {
        super(text);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setRolloverEnabled(true);
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (getModel().isRollover() || getModel().isPressed()) {
            Color color = UIManager.getColor(getModel().isPressed()
                    ? "Menu.button.pressedBackground" : "Menu.button.hoverBackground");
            if (color != null) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    int margen = 2;
                    g2.setColor(color);
                    g2.fillRoundRect(margen, margen,
                            Math.max(0, getWidth() - margen * 2),
                            Math.max(0, getHeight() - margen * 2), 12, 12);
                } finally {
                    g2.dispose();
                }
            }
        }
        // El texto/icono, foco y accesibilidad siguen siendo los de JButton.
        super.paintComponent(g);
        if (getModel().isSelected()) {
            Graphics2D indicador = (Graphics2D) g.create();
            try {
                indicador.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                Color verde = UIManager.getColor("App.brandColor");
                indicador.setColor(verde == null ? new Color(132, 191, 78) : verde);
                int x = getComponentOrientation().isLeftToRight() ? 3 : getWidth() - 6;
                indicador.fillRoundRect(x, (getHeight() - 14) / 2, 3, 14, 3, 3);
            } finally {
                indicador.dispose();
            }
        }
    }
}
