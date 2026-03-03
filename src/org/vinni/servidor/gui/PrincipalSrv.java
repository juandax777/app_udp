package org.vinni.servidor.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.io.IOException;
import java.net.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Author: Vinni
 * Modificado: Servidor UDP con broadcast a N clientes
 */
public class PrincipalSrv extends JFrame {

    private final int PORT = 12345;
    // Lista thread-safe para almacenar los clientes conectados (IP:Puerto)
    private final CopyOnWriteArrayList<SocketAddress> clientesConectados = new CopyOnWriteArrayList<>();
    private DatagramSocket socketudp;

    /**
     * Creates new form Principal1
     */
    public PrincipalSrv() {
        initComponents();
        this.mensajesTxt.setEditable(false);
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {
        this.setTitle("Servidor UDP - Broadcast");

        bIniciar = new JButton();
        jLabel1 = new JLabel();
        mensajesTxt = new JTextArea();
        jScrollPane1 = new JScrollPane();

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        getContentPane().setLayout(null);

        bIniciar.setFont(new java.awt.Font("Segoe UI", 0, 18));
        bIniciar.setText("INICIAR SERVIDOR");
        bIniciar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                bIniciarActionPerformed(evt);
            }
        });
        getContentPane().add(bIniciar);
        bIniciar.setBounds(150, 50, 250, 40);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel1.setForeground(new java.awt.Color(204, 0, 0));
        jLabel1.setText("SERVIDOR UDP - BROADCAST");
        getContentPane().add(jLabel1);
        jLabel1.setBounds(130, 10, 250, 17);

        mensajesTxt.setColumns(25);
        mensajesTxt.setRows(5);

        jScrollPane1.setViewportView(mensajesTxt);

        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(20, 110, 520, 160);

        setSize(new java.awt.Dimension(570, 330));
        setLocationRelativeTo(null);
    }// </editor-fold>

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new PrincipalSrv().setVisible(true);
            }
        });
    }

    private void bIniciarActionPerformed(java.awt.event.ActionEvent evt) {
        iniciar();
    }

    public void iniciar() {
        mensajesTxt.append("Servidor UDP iniciado en el puerto " + PORT + "\n");
        byte[] buf = new byte[1024];

        new Thread(() -> {
            try {
                socketudp = new DatagramSocket(PORT);
                this.bIniciar.setEnabled(false);

                while (true) {
                    mensajesTxt.append("Escuchando ...\n");
                    DatagramPacket dp = new DatagramPacket(buf, buf.length);
                    socketudp.receive(dp);

                    // Extraer mensaje con el largo correcto (sin basura)
                    String mensajeRecibido = new String(dp.getData(), 0, dp.getLength()).trim();

                    // Obtener dirección del remitente
                    InetSocketAddress remitente = new InetSocketAddress(dp.getAddress(), dp.getPort());

                    // Registrar cliente si es nuevo
                    if (!clientesConectados.contains(remitente)) {
                        clientesConectados.add(remitente);
                        mensajesTxt.append("Nuevo cliente conectado: " + remitente + "\n");
                        mensajesTxt.append("Total clientes: " + clientesConectados.size() + "\n");
                    }

                    // Si es mensaje de registro, no hacer broadcast
                    if ("__REGISTER__".equals(mensajeRecibido)) {
                        // Enviar confirmación solo al cliente que se registró
                        String bienvenida = "[Servidor] Bienvenido, estás conectado.";
                        DatagramPacket respuesta = MiDatagrama.crearDataG(
                                dp.getAddress().getHostAddress(), dp.getPort(), bienvenida);
                        socketudp.send(respuesta);
                        continue;
                    }

                    mensajesTxt.append("Mensaje de " + remitente + ": " + mensajeRecibido + "\n");

                    // BROADCAST: Reenviar el mensaje a TODOS los clientes conectados
                    String mensajeBroadcast = "[" + remitente.getAddress().getHostAddress()
                            + ":" + remitente.getPort() + "] " + mensajeRecibido;

                    for (SocketAddress cliente : clientesConectados) {
                        InetSocketAddress destino = (InetSocketAddress) cliente;
                        DatagramPacket paqueteBroadcast = MiDatagrama.crearDataG(
                                destino.getAddress().getHostAddress(),
                                destino.getPort(),
                                mensajeBroadcast);
                        socketudp.send(paqueteBroadcast);
                    }

                    mensajesTxt.append("Broadcast enviado a " + clientesConectados.size() + " cliente(s)\n");
                }

            } catch (SocketException ex) {
                Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
            } catch (IOException ex) {
                Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
            }
        }).start();
    }

    // Variables declaration - do not modify
    private JButton bIniciar;
    private JLabel jLabel1;
    private JTextArea mensajesTxt;
    private JScrollPane jScrollPane1;
}