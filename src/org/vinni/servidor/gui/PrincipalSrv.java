package org.vinni.servidor.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.io.IOException;
import java.net.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Author: Vinni
 * Modificado: Servidor UDP con enrutamiento de mensajes privados entre clientes
 */
public class PrincipalSrv extends JFrame {

    private final int PORT = 12345;
    // Mapa thread-safe: alias del cliente -> dirección (IP:Puerto)
    private final ConcurrentHashMap<String, InetSocketAddress> clientesConectados = new ConcurrentHashMap<>();
    private DatagramSocket socketudp;

    public PrincipalSrv() {
        initComponents();
        this.mensajesTxt.setEditable(false);
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {
        this.setTitle("Servidor UDP - Mensajes Privados");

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
        jLabel1.setText("SERVIDOR UDP - MENSAJES PRIVADOS");
        getContentPane().add(jLabel1);
        jLabel1.setBounds(100, 10, 320, 17);

        mensajesTxt.setColumns(25);
        mensajesTxt.setRows(5);

        jScrollPane1.setViewportView(mensajesTxt);

        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(20, 110, 520, 160);

        setSize(new java.awt.Dimension(570, 330));
        setLocationRelativeTo(null);
    }// </editor-fold>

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

                    String mensajeRecibido = new String(dp.getData(), 0, dp.getLength()).trim();
                    InetSocketAddress remitente = new InetSocketAddress(dp.getAddress(), dp.getPort());

                    // REGISTRO: formato __REGISTER__:alias
                    if (mensajeRecibido.startsWith("__REGISTER__:")) {
                        String alias = mensajeRecibido.substring("__REGISTER__:".length());
                        clientesConectados.put(alias, remitente);
                        mensajesTxt.append("Cliente registrado: " + alias + " -> " + remitente + "\n");
                        mensajesTxt.append("Total clientes: " + clientesConectados.size() + "\n");

                        // Enviar confirmación al cliente
                        String bienvenida = "[Servidor] Bienvenido " + alias + ", estás conectado.";
                        DatagramPacket respuesta = MiDatagrama.crearDataG(
                                dp.getAddress().getHostAddress(), dp.getPort(), bienvenida);
                        socketudp.send(respuesta);

                        // Enviar lista de usuarios conectados a TODOS los clientes
                        enviarListaUsuarios();
                        continue;
                    }

                    // SOLICITAR LISTA: el cliente pide la lista actualizada
                    if ("__LIST__".equals(mensajeRecibido)) {
                        enviarListaUsuarios();
                        continue;
                    }

                    // MENSAJE PRIVADO: formato __MSG__:destinatario:mensaje
                    if (mensajeRecibido.startsWith("__MSG__:")) {
                        String contenido = mensajeRecibido.substring("__MSG__:".length());
                        int separador = contenido.indexOf(":");
                        if (separador == -1) continue;

                        String destinatario = contenido.substring(0, separador);
                        String mensaje = contenido.substring(separador + 1);

                        // Buscar alias del remitente
                        String aliasRemitente = buscarAlias(remitente);

                        mensajesTxt.append("Mensaje de " + aliasRemitente + " para " + destinatario + ": " + mensaje + "\n");

                        // Buscar destino en el mapa
                        InetSocketAddress destino = clientesConectados.get(destinatario);
                        if (destino != null) {
                            String mensajePrivado = "[Privado de " + aliasRemitente + "] " + mensaje;
                            DatagramPacket paqueteDestino = MiDatagrama.crearDataG(
                                    destino.getAddress().getHostAddress(),
                                    destino.getPort(),
                                    mensajePrivado);
                            socketudp.send(paqueteDestino);

                            // Confirmación al remitente
                            String confirmacion = "[Tú -> " + destinatario + "] " + mensaje;
                            DatagramPacket paqueteConfirm = MiDatagrama.crearDataG(
                                    remitente.getAddress().getHostAddress(),
                                    remitente.getPort(),
                                    confirmacion);
                            socketudp.send(paqueteConfirm);

                            mensajesTxt.append("Mensaje enrutado exitosamente.\n");
                        } else {
                            // Destinatario no encontrado
                            String error = "[Servidor] Usuario '" + destinatario + "' no encontrado.";
                            DatagramPacket paqueteError = MiDatagrama.crearDataG(
                                    remitente.getAddress().getHostAddress(),
                                    remitente.getPort(),
                                    error);
                            socketudp.send(paqueteError);
                            mensajesTxt.append("Destinatario no encontrado: " + destinatario + "\n");
                        }
                    }
                }

            } catch (SocketException ex) {
                Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
            } catch (IOException ex) {
                Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
            }
        }).start();
    }

    /**
     * Busca el alias de un cliente por su dirección
     */
    private String buscarAlias(InetSocketAddress direccion) {
        for (var entry : clientesConectados.entrySet()) {
            if (entry.getValue().equals(direccion)) {
                return entry.getKey();
            }
        }
        return "Desconocido";
    }

    /**
     * Envía la lista de usuarios conectados a todos los clientes
     */
    private void enviarListaUsuarios() throws IOException {
        StringBuilder lista = new StringBuilder("__USERLIST__:");
        for (String alias : clientesConectados.keySet()) {
            lista.append(alias).append(",");
        }
        String listaStr = lista.toString();
        if (listaStr.endsWith(",")) {
            listaStr = listaStr.substring(0, listaStr.length() - 1);
        }

        for (InetSocketAddress cliente : clientesConectados.values()) {
            DatagramPacket paquete = MiDatagrama.crearDataG(
                    cliente.getAddress().getHostAddress(),
                    cliente.getPort(),
                    listaStr);
            socketudp.send(paquete);
        }
    }

    // Variables declaration
    private JButton bIniciar;
    private JLabel jLabel1;
    private JTextArea mensajesTxt;
    private JScrollPane jScrollPane1;
}