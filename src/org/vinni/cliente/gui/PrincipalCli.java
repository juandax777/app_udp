package org.vinni.cliente.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Cliente UDP con mensajería privada y transferencia de archivos (vía servidor)
 */
public class PrincipalCli extends JFrame {

    private final int PORT = 12345;
    private final String SERVER_IP = "127.0.0.1";
    private DatagramSocket canal;
    private String miAlias;

    // Carpeta de descargas
    private final File carpetaRecibidos = new File("recibidos");

    // Estado de archivos entrantes: nombreArchivo -> buffer de salida/estado
    private final Map<String, FileReceiveState> archivosEnRecepcion = new HashMap<>();

    // Parámetros de chunk (importante que no sea muy grande por UDP)
    private static final int CHUNK_BYTES = 1200; // seguro para localhost/LAN
    private static final int MAX_BASE64_PER_PACKET = 4096; // orientación (no estricto)

    public PrincipalCli() {
        miAlias = JOptionPane.showInputDialog(null,
                "Ingresa tu nombre de usuario:",
                "Registro de Cliente",
                JOptionPane.QUESTION_MESSAGE);

        if (miAlias == null || miAlias.trim().isEmpty()) miAlias = "Usuario" + System.currentTimeMillis();
        miAlias = miAlias.trim();

        if (!carpetaRecibidos.exists()) carpetaRecibidos.mkdirs();

        initComponents();
        this.btEnviar.setEnabled(true);
        this.mensajesTxt.setEditable(false);
        conectarAlServidor();
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {

        this.setTitle("Cliente: " + miAlias + " - Privado (MSG/FILE)");
        jLabel1 = new JLabel();
        jScrollPane1 = new JScrollPane();
        mensajesTxt = new JTextArea();
        mensajeTxt = new JTextField();
        jLabel2 = new JLabel();
        jLabelDest = new JLabel();
        btEnviar = new JButton();
        btNuevoCliente = new JButton();
        btEnviarArchivo = new JButton();
        btRevisarRecibidos = new JButton();
        cbDestinatario = new JComboBox<>();

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        getContentPane().setLayout(null);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel1.setForeground(new java.awt.Color(204, 0, 0));
        jLabel1.setText("PRIVADO - " + miAlias.toUpperCase());
        getContentPane().add(jLabel1);
        jLabel1.setBounds(160, 10, 300, 17);

        btNuevoCliente.setFont(new java.awt.Font("Verdana", 0, 12));
        btNuevoCliente.setText("+ Nuevo Cliente");
        btNuevoCliente.addActionListener(evt -> btNuevoClienteActionPerformed(evt));
        getContentPane().add(btNuevoCliente);
        btNuevoCliente.setBounds(30, 40, 160, 30);

        btRevisarRecibidos.setFont(new java.awt.Font("Verdana", 0, 12));
        btRevisarRecibidos.setText("Revisar recibidos");
        btRevisarRecibidos.addActionListener(evt -> abrirCarpetaRecibidos());
        getContentPane().add(btRevisarRecibidos);
        btRevisarRecibidos.setBounds(200, 40, 160, 30);

        btEnviarArchivo.setFont(new java.awt.Font("Verdana", 0, 12));
        btEnviarArchivo.setText("Enviar archivo");
        btEnviarArchivo.addActionListener(evt -> enviarArchivo());
        getContentPane().add(btEnviarArchivo);
        btEnviarArchivo.setBounds(370, 40, 120, 30);

        jLabelDest = new JLabel();
        jLabelDest.setFont(new java.awt.Font("Verdana", 0, 14));
        jLabelDest.setText("Para:");
        getContentPane().add(jLabelDest);
        jLabelDest.setBounds(20, 85, 50, 30);

        cbDestinatario.setFont(new java.awt.Font("Verdana", 0, 14));
        getContentPane().add(cbDestinatario);
        cbDestinatario.setBounds(70, 85, 250, 30);

        jLabel2.setFont(new java.awt.Font("Verdana", 0, 14));
        jLabel2.setText("Mensaje:");
        getContentPane().add(jLabel2);
        jLabel2.setBounds(20, 125, 120, 30);

        mensajeTxt.setFont(new java.awt.Font("Verdana", 0, 14));
        getContentPane().add(mensajeTxt);
        mensajeTxt.setBounds(40, 155, 350, 30);

        btEnviar.setFont(new java.awt.Font("Verdana", 0, 14));
        btEnviar.setText("Enviar");
        btEnviar.addActionListener(evt -> btEnviarActionPerformed(evt));
        getContentPane().add(btEnviar);
        btEnviar.setBounds(327, 190, 120, 27);

        mensajesTxt.setColumns(20);
        mensajesTxt.setRows(5);
        jScrollPane1.setViewportView(mensajesTxt);
        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(30, 230, 460, 140);

        setSize(new java.awt.Dimension(540, 430));
        setLocationRelativeTo(null);
    }

    private void btEnviarActionPerformed(java.awt.event.ActionEvent evt) {
        enviarMensaje();
    }

    private void btNuevoClienteActionPerformed(java.awt.event.ActionEvent evt) {
        java.awt.EventQueue.invokeLater(() -> {
            PrincipalCli nuevoCliente = new PrincipalCli();
            nuevoCliente.setVisible(true);
            nuevoCliente.setLocation(getX() + 30, getY() + 30);
        });
    }

    private void conectarAlServidor() {
        try {
            canal = new DatagramSocket();
            mensajesTxt.append("Conectando como '" + miAlias + "'...\n");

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
            byte[] buffer = new byte[65507];
            while (true) {
                try {
                    DatagramPacket paqueteRecibido = new DatagramPacket(buffer, buffer.length);
                    canal.receive(paqueteRecibido);
                    String payload = new String(paqueteRecibido.getData(), 0, paqueteRecibido.getLength()).trim();

                    if (payload.startsWith("__USERLIST__:")) {
                        procesarUserList(payload);
                    } else if (payload.startsWith("__FILE_META__:")) {
                        procesarFileMeta(payload);
                    } else if (payload.startsWith("__FILE_CHUNK__:")) {
                        procesarFileChunk(payload);
                    } else {
                        SwingUtilities.invokeLater(() -> mensajesTxt.append(payload + "\n"));
                    }

                } catch (IOException ex) {
                    Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
                    break;
                }
            }
        }).start();
    }

    private void procesarUserList(String payload) {
        String listaStr = payload.substring("__USERLIST__:".length());
        String[] usuarios = listaStr.split(",");
        SwingUtilities.invokeLater(() -> {
            cbDestinatario.removeAllItems();
            for (String usuario : usuarios) {
                String u = usuario.trim();
                if (!u.equals(miAlias) && !u.isEmpty()) cbDestinatario.addItem(u);
            }
        });
    }

    /**
     * Payload esperado (reenviado por servidor):
     * __FILE_META__:dest:from=ALIAS:nombre:tamano:chunksTotal:chunkSize
     */
    private void procesarFileMeta(String payload) {
        try {
            String data = payload.substring("__FILE_META__:".length());
            // data = dest:from=alias:nombre:tamano:chunksTotal:chunkSize
            String[] parts = data.split(":", 6);
            if (parts.length < 6) return;

            String fromPart = parts[1]; // from=alias
            String from = fromPart.startsWith("from=") ? fromPart.substring("from=".length()) : "Desconocido";
            String nombre = parts[2];
            long tamano = Long.parseLong(parts[3]);
            int chunksTotal = Integer.parseInt(parts[4]);
            int chunkSize = Integer.parseInt(parts[5]);

            File out = new File(carpetaRecibidos, nombre);
            FileReceiveState st = new FileReceiveState(out, tamano, chunksTotal, chunkSize, from);
            archivosEnRecepcion.put(nombre, st);

            SwingUtilities.invokeLater(() -> mensajesTxt.append(
                    "[Archivo] Recibiendo '" + nombre + "' de " + from + " (" + tamano + " bytes, " + chunksTotal + " chunks)\n"
            ));

        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> mensajesTxt.append("[Archivo] Error procesando META\n"));
        }
    }

    /**
     * Payload esperado (reenviado por servidor):
     * __FILE_CHUNK__:dest:from=ALIAS:nombre:chunkIndex:base64
     */
    private void procesarFileChunk(String payload) {
        try {
            String data = payload.substring("__FILE_CHUNK__:".length());
            // data = dest:from=alias:nombre:chunkIndex:base64
            String[] parts = data.split(":", 5);
            if (parts.length < 5) return;

            String fromPart = parts[1];
            String from = fromPart.startsWith("from=") ? fromPart.substring("from=".length()) : "Desconocido";
            String nombre = parts[2];
            int chunkIndex = Integer.parseInt(parts[3]);
            String b64 = parts[4];

            FileReceiveState st = archivosEnRecepcion.get(nombre);
            if (st == null) {
                // META no llegó o se perdió
                SwingUtilities.invokeLater(() -> mensajesTxt.append("[Archivo] Chunk recibido sin META para '" + nombre + "'\n"));
                return;
            }

            byte[] chunk = Base64.getDecoder().decode(b64);
            st.writeChunk(chunkIndex, chunk);

            if (st.isComplete()) {
                st.close();
                archivosEnRecepcion.remove(nombre);
                SwingUtilities.invokeLater(() -> mensajesTxt.append(
                        "[Archivo] Recibido completo '" + nombre + "' de " + from + ". Guardado en: " + st.getFile().getAbsolutePath() + "\n"
                ));
            }

        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> mensajesTxt.append("[Archivo] Error procesando CHUNK\n"));
        }
    }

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
            String msg = "__MSG__:" + destinatario + ":" + mensaje;
            DatagramPacket mensajeDG = MiDatagrama.crearDataG(SERVER_IP, PORT, msg);
            canal.send(mensajeDG);
            mensajeTxt.setText("");
        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("Error al enviar mensaje.\n");
        }
    }

    private void enviarArchivo() {
        String destinatario = (String) cbDestinatario.getSelectedItem();
        if (destinatario == null || destinatario.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Selecciona un destinatario");
            return;
        }

        JFileChooser chooser = new JFileChooser();
        int res = chooser.showOpenDialog(this);
        if (res != JFileChooser.APPROVE_OPTION) return;

        File file = chooser.getSelectedFile();
        if (file == null || !file.exists()) return;

        try {
            byte[] all = Files.readAllBytes(file.toPath());
            String nombre = file.getName();
            long tamano = all.length;

            int chunksTotal = (int) Math.ceil((double) all.length / CHUNK_BYTES);

            // Enviar META
            String meta = "__FILE_META__:" + destinatario + ":" + nombre + ":" + tamano + ":" + chunksTotal + ":" + CHUNK_BYTES;
            canal.send(MiDatagrama.crearDataG(SERVER_IP, PORT, meta));

            SwingUtilities.invokeLater(() -> mensajesTxt.append(
                    "[Archivo] Enviando '" + nombre + "' a " + destinatario + " (" + tamano + " bytes, " + chunksTotal + " chunks)\n"
            ));

            // Enviar CHUNKS (base64)
            for (int i = 0; i < chunksTotal; i++) {
                int start = i * CHUNK_BYTES;
                int end = Math.min(all.length, start + CHUNK_BYTES);
                byte[] chunk = new byte[end - start];
                System.arraycopy(all, start, chunk, 0, chunk.length);

                String b64 = Base64.getEncoder().encodeToString(chunk);
                if (b64.length() > MAX_BASE64_PER_PACKET) {
                    // orientación (no estricto) para evitar datagramas enormes
                }

                String chunkMsg = "__FILE_CHUNK__:" + destinatario + ":" + nombre + ":" + i + ":" + b64;
                canal.send(MiDatagrama.crearDataG(SERVER_IP, PORT, chunkMsg));
            }

            SwingUtilities.invokeLater(() -> mensajesTxt.append("[Archivo] Envío finalizado (UDP, sin ACK).\n"));

        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            mensajesTxt.append("[Archivo] Error enviando archivo.\n");
        }
    }

    private void abrirCarpetaRecibidos() {
        try {
            if (!carpetaRecibidos.exists()) carpetaRecibidos.mkdirs();

            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(carpetaRecibidos);
            } else {
                JOptionPane.showMessageDialog(this, "Carpeta de recibidos: " + carpetaRecibidos.getAbsolutePath());
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "No se pudo abrir la carpeta: " + carpetaRecibidos.getAbsolutePath());
        }
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> new PrincipalCli().setVisible(true));
    }

    // Variables declaration
    private JButton btEnviar;
    private JButton btNuevoCliente;
    private JButton btEnviarArchivo;
    private JButton btRevisarRecibidos;
    private JLabel jLabel1;
    private JLabel jLabel2;
    private JLabel jLabelDest;
    private JScrollPane jScrollPane1;
    private JTextArea mensajesTxt;
    private JTextField mensajeTxt;
    private JComboBox<String> cbDestinatario;

    // Estado interno recepción
    private static class FileReceiveState {
        private final File file;
        private final long totalBytes;
        private final int totalChunks;
        private final int chunkSize;
        private final String from;
        private final RandomAccessFile raf;
        private int chunksRecibidos = 0;
        private final boolean[] recibido;

        FileReceiveState(File file, long totalBytes, int totalChunks, int chunkSize, String from) throws IOException {
            this.file = file;
            this.totalBytes = totalBytes;
            this.totalChunks = totalChunks;
            this.chunkSize = chunkSize;
            this.from = from;
            this.raf = new RandomAccessFile(file, "rw");
            this.recibido = new boolean[totalChunks];
        }

        void writeChunk(int index, byte[] data) throws IOException {
            if (index < 0 || index >= totalChunks) return;
            if (recibido[index]) return;

            raf.seek((long) index * chunkSize);
            raf.write(data);
            recibido[index] = true;
            chunksRecibidos++;
        }

        boolean isComplete() {
            return chunksRecibidos >= totalChunks;
        }

        void close() throws IOException {
            raf.close();
        }

        File getFile() { return file; }
    }
}