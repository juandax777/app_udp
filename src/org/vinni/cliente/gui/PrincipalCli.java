package org.vinni.cliente.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.io.IOException;
import java.net.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * author: Vinni 2024
 * Modificado: Cliente UDP con hilo receptor para chat broadcast
 */
public class PrincipalCli extends JFrame {

    private final int PORT = 12345;
    private final String SERVER_IP = "127.0.0.1";
    private DatagramSocket canal;

    /**
     * Creates new form Principal1
     */
    public PrincipalCli() {
        initComponents();
        this.btEnviar.setEnabled(true);
        this.mensajesTxt.setEditable(false);
        conectarAlServidor();
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        this.setTitle("Cliente UDP - Chat");
        jLabel1 = new JLabel();
        jScrollPane1 = new JScrollPane();
        mensajesTxt = new JTextArea();
        mensajeTxt = new JTextField();
        jLabel2 = new JLabel();
        btEnviar = new JButton();

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        getContentPane().setLayout(null);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel1.setForeground(new java.awt.Color(204, 0, 0));
        jLabel1.setText("CLIENTE UDP - CHAT");
        getContentPane().add(jLabel1);
        jLabel1.setBounds(140, 10, 250, 17);

        mensajesTxt.setColumns(20);
        mensajesTxt.setRows(5);

        jScrollPane1.setViewportView(mensajesTxt);

        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(30, 210, 410, 110);

        mensajeTxt.setFont(new java.awt.Font("Verdana", 0, 14));
        getContentPane().add(mensajeTxt);
        mensajeTxt.setBounds(40, 120, 350, 30);

        jLabel2.setFont(new java.awt.Font("Verdana", 0, 14));
        jLabel2.setText("Mensaje:");
        getContentPane().add(jLabel2);
        jLabel2.setBounds(20, 90, 120, 30);

        btEnviar.setFont(new java.awt.Font("Verdana", 0, 14));
        btEnviar.setText("Enviar");
        btEnviar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btEnviarActionPerformed(evt);
            }
        });
        getContentPane().add(btEnviar);
        btEnviar.setBounds(327, 160, 120, 27);

        setSize(new java.awt.Dimension(491, 375));
        setLocationRelativeTo(null);
    }// </editor-fold>

    private void btEnviarActionPerformed(java.awt.event.ActionEvent evt) {
        this.enviarMensaje();
    }

    /**
     * Conectar al servidor: crea el socket, se registra y lanza el hilo receptor
     */
    private void conectarAlServidor() {
        try {
            // Crear un solo socket reutilizable (puerto aleatorio asignado por el SO)
            canal = new DatagramSocket();
            mensajesTxt.append("Conectando al servidor " + SERVER_IP + ":" + PORT + "...\n");

            // Enviar mensaje de registro al servidor
            DatagramPacket registro = MiDatagrama.crearDataG(SERVER_IP, PORT, "__REGISTER__");
            canal.send(registro);

            // Iniciar hilo receptor para escuchar mensajes del servidor
            iniciarHiloReceptor();

        } catch (SocketException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al conectar con el servidor.\n");
        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al enviar registro.\n");
        }
    }

    /**
     * Hilo que escucha continuamente los mensajes que el servidor envía (broadcast)
     */
    private void iniciarHiloReceptor() {
        new Thread(() -> {
            byte[] buffer = new byte[1024];
            while (true) {
                try {
                    DatagramPacket paqueteRecibido = new DatagramPacket(buffer, buffer.length);
                    canal.receive(paqueteRecibido);
                    String mensaje = new String(paqueteRecibido.getData(), 0, paqueteRecibido.getLength()).trim();

                    // Actualizar el JTextArea en el hilo de Swing
                    SwingUtilities.invokeLater(() -> {
                        mensajesTxt.append(mensaje + "\n");
                    });

                } catch (IOException ex) {
                    Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
                    break;
                }
            }
        }).start();
    }

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new PrincipalCli().setVisible(true);
            }
        });
    }

    // Variables declaration - do not modify
    private JButton btEnviar;
    private JLabel jLabel1;
    private JLabel jLabel2;
    private JScrollPane jScrollPane1;
    private JTextArea mensajesTxt;
    private JTextField mensajeTxt;
    // End of variables declaration

    private void enviarMensaje() {
        String mensaje = mensajeTxt.getText();
        if (mensaje.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay mensaje para enviar");
            return;
        }
        try {
            DatagramPacket mensajeDG = MiDatagrama.crearDataG(SERVER_IP, PORT, mensaje);
            canal.send(mensajeDG);
            mensajeTxt.setText(""); // Limpiar campo de texto después de enviar
        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al enviar mensaje.\n");
        }
    }
}