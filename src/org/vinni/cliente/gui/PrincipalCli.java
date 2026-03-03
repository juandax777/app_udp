package org.vinni.cliente.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.io.IOException;
import java.net.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * author: Vinni 2024
 * Modificado: Cliente UDP con mensajería privada a un cliente específico
 */
public class PrincipalCli extends JFrame {

    private final int PORT = 12345;
    private final String SERVER_IP = "127.0.0.1";
    private DatagramSocket canal;
    private String miAlias;

    public PrincipalCli() {
        // Pedir alias al usuario antes de inicializar
        miAlias = JOptionPane.showInputDialog(null,
                "Ingresa tu nombre de usuario:",
                "Registro de Cliente",
                JOptionPane.QUESTION_MESSAGE);

        if (miAlias == null || miAlias.trim().isEmpty()) {
            miAlias = "Usuario" + System.currentTimeMillis();
        }
        miAlias = miAlias.trim();

        initComponents();
        this.btEnviar.setEnabled(true);
        this.mensajesTxt.setEditable(false);
        conectarAlServidor();
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {

        this.setTitle("Cliente: " + miAlias + " - Chat Privado");
        jLabel1 = new JLabel();
        jScrollPane1 = new JScrollPane();
        mensajesTxt = new JTextArea();
        mensajeTxt = new JTextField();
        jLabel2 = new JLabel();
        jLabelDest = new JLabel();
        btEnviar = new JButton();
        btNuevoCliente = new JButton();
        cbDestinatario = new JComboBox<>();

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        getContentPane().setLayout(null);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel1.setForeground(new java.awt.Color(204, 0, 0));
        jLabel1.setText("CHAT PRIVADO - " + miAlias.toUpperCase());
        getContentPane().add(jLabel1);
        jLabel1.setBounds(120, 10, 300, 17);

        // Botón Nuevo Cliente
        btNuevoCliente.setFont(new java.awt.Font("Verdana", 0, 12));
        btNuevoCliente.setText("+ Nuevo Cliente");
        btNuevoCliente.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btNuevoClienteActionPerformed(evt);
            }
        });
        getContentPane().add(btNuevoCliente);
        btNuevoCliente.setBounds(30, 40, 160, 30);

        // Label Destinatario
        jLabelDest.setFont(new java.awt.Font("Verdana", 0, 14));
        jLabelDest.setText("Para:");
        getContentPane().add(jLabelDest);
        jLabelDest.setBounds(20, 85, 50, 30);

        // ComboBox Destinatario
        cbDestinatario.setFont(new java.awt.Font("Verdana", 0, 14));
        getContentPane().add(cbDestinatario);
        cbDestinatario.setBounds(70, 85, 250, 30);

        // Label Mensaje
        jLabel2.setFont(new java.awt.Font("Verdana", 0, 14));
        jLabel2.setText("Mensaje:");
        getContentPane().add(jLabel2);
        jLabel2.setBounds(20, 125, 120, 30);

        mensajeTxt.setFont(new java.awt.Font("Verdana", 0, 14));
        getContentPane().add(mensajeTxt);
        mensajeTxt.setBounds(40, 155, 350, 30);

        btEnviar.setFont(new java.awt.Font("Verdana", 0, 14));
        btEnviar.setText("Enviar");
        btEnviar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btEnviarActionPerformed(evt);
            }
        });
        getContentPane().add(btEnviar);
        btEnviar.setBounds(327, 190, 120, 27);

        mensajesTxt.setColumns(20);
        mensajesTxt.setRows(5);

        jScrollPane1.setViewportView(mensajesTxt);

        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(30, 230, 410, 120);

        setSize(new java.awt.Dimension(491, 410));
        setLocationRelativeTo(null);
    }// </editor-fold>

    private void btEnviarActionPerformed(java.awt.event.ActionEvent evt) {
        this.enviarMensaje();
    }

    private void btNuevoClienteActionPerformed(java.awt.event.ActionEvent evt) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                PrincipalCli nuevoCliente = new PrincipalCli();
                nuevoCliente.setVisible(true);
                nuevoCliente.setLocation(getX() + 30, getY() + 30);
            }
        });
    }

    private void conectarAlServidor() {
        try {
            canal = new DatagramSocket();
            mensajesTxt.append("Conectando como '" + miAlias + "'...\n");

            // Registrar con alias en el servidor
            DatagramPacket registro = MiDatagrama.crearDataG(SERVER_IP, PORT, "__REGISTER__:" + miAlias);
            canal.send(registro);

            iniciarHiloReceptor();

        } catch (SocketException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al conectar con el servidor.\n");
        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al enviar registro.\n");
        }
    }

    private void iniciarHiloReceptor() {
        new Thread(() -> {
            byte[] buffer = new byte[1024];
            while (true) {
                try {
                    DatagramPacket paqueteRecibido = new DatagramPacket(buffer, buffer.length);
                    canal.receive(paqueteRecibido);
                    String mensaje = new String(paqueteRecibido.getData(), 0, paqueteRecibido.getLength()).trim();

                    // Si es lista de usuarios, actualizar el ComboBox
                    if (mensaje.startsWith("__USERLIST__:")) {
                        String listaStr = mensaje.substring("__USERLIST__:".length());
                        String[] usuarios = listaStr.split(",");
                        SwingUtilities.invokeLater(() -> {
                            cbDestinatario.removeAllItems();
                            for (String usuario : usuarios) {
                                // No mostrar mi propio alias en la lista
                                if (!usuario.trim().equals(miAlias) && !usuario.trim().isEmpty()) {
                                    cbDestinatario.addItem(usuario.trim());
                                }
                            }
                        });
                    } else {
                        // Mensaje normal: mostrarlo en pantalla
                        SwingUtilities.invokeLater(() -> {
                            mensajesTxt.append(mensaje + "\n");
                        });
                    }

                } catch (IOException ex) {
                    Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
                    break;
                }
            }
        }).start();
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new PrincipalCli().setVisible(true);
            }
        });
    }

    // Variables declaration
    private JButton btEnviar;
    private JButton btNuevoCliente;
    private JLabel jLabel1;
    private JLabel jLabel2;
    private JLabel jLabelDest;
    private JScrollPane jScrollPane1;
    private JTextArea mensajesTxt;
    private JTextField mensajeTxt;
    private JComboBox<String> cbDestinatario;

    private void enviarMensaje() {
        String mensaje = mensajeTxt.getText();
        String destinatario = (String) cbDestinatario.getSelectedItem();

        if (mensaje.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay mensaje para enviar");
            return;
        }
        if (destinatario == null || destinatario.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Selecciona un destinatario");
            return;
        }

        try {
            // Formato: __MSG__:destinatario:mensaje
            String mensajePrivado = "__MSG__:" + destinatario + ":" + mensaje;
            DatagramPacket mensajeDG = MiDatagrama.crearDataG(SERVER_IP, PORT, mensajePrivado);
            canal.send(mensajeDG);
            mensajeTxt.setText("");
        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al enviar mensaje.\n");
        }
    }
}