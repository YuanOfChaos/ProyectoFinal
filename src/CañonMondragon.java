import com.jogamp.opengl.*;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.util.FPSAnimator;
import com.jogamp.opengl.util.gl2.GLUT;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.nio.ByteBuffer;

public class CañonMondragon extends GLJPanel implements GLEventListener, KeyListener, MouseListener, MouseMotionListener, MouseWheelListener {

    private final GLU glu = new GLU();
    private final GLUT glut = new GLUT();
    private final int FPS = 60;
    // Textura del suelo
    private int texturaSuelo = -1;
    private boolean texturaCargada = false;

    // Cámara
    private float camX = 0f, camY = 3f, camZ = 15f;
    private float camRotX = 20f, camRotY = 0f;
    private Point lastMouse = null;
    private float cameraDistance = 15f;
    // En las variables de la clase, agrega:
    private float cameraDistanceBehind = 8.0f;  // Distancia detrás del cañón
    private float cameraHeight = 3.0f;          // Altura de la cámara
    private float cameraSideOffset = 0f;        // Desplazamiento lateral
    private float cameraAngleOffset = 0f;       // Ángulo lateral (para orbitar)
    
    private float lightSphereX = 5.0f;    // Posición X de la esfera de luz
    private float lightSphereY = 3.0f;    // Posición Y de la esfera de luz
    private float lightSphereZ = 5.0f;    // Posición Z de la esfera de luz
    private boolean lightSphereSelected = false; // Si la esfera está seleccionada
    private float[] lightSphereColor = {1.0f, 0.8f, 0.2f, 1.0f}; // Color de la luz (amarillo/naranja)
    private float lightSphereIntensity = 1.0f; // Intensidad de la luz (0.0 - 2.0)
    private int activeLight = 2; // Luz activa (0, 1, 2)

    // CAÑÓN - posición y movimiento
    private float cannonX = 0f; // Posición X del cañón
    private float cannonY = 0f;
    private float cannonZ = 1f; // Posición Z del cañón
    private float cannonAngleVertical = 25f; // Elevación (0-80)
    private float cannonAngleHorizontal = 0f; // Rotación horizontal (0-360)
    private float cannonRecoil = 0f; // Recoil animation

    // Proyectiles mejorados
    private final ArrayList<Bala> balas = new ArrayList<>();

    // Sistema de partículas para humo y efectos
    private final ArrayList<Particle> particulas = new ArrayList<>();
    private final ArrayList<LightSphere> esferasLuz = new ArrayList<>();
    
    

    // Clases internas mejoradas
    private static class Bala {
        float x, y, z;
        float vx, vy, vz;
        boolean activa = true;
        float tiempoVida = 0f;
        float[] trail = new float[15 * 3]; // Trail positions
        int trailIndex = 0;

        Bala(float x, float y, float z, float vx, float vy, float vz) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            // Initialize trail
            for (int i = 0; i < trail.length; i += 3) {
                trail[i] = x;
                trail[i+1] = y;
                trail[i+2] = z;
            }
        }

        void actualizar() {
            if (!activa) return;
            tiempoVida += 0.016f; // ~60 FPS
            
            x += vx; y += vy; z += vz;
            vy -= 0.0098f; // Gravedad más realista
            
            // Air resistance
            vx *= 0.995f;
            vz *= 0.995f;
            
            // Update trail
            trailIndex = (trailIndex + 3) % trail.length;
            trail[trailIndex] = x;
            trail[trailIndex+1] = y;
            trail[trailIndex+2] = z;

            // Rebote contra el suelo
            if (y < 0.2f) {
                y = 0.2f;
                float impacto = Math.abs(vy);
                vy = -vy * 0.35f; // Energy loss
                vx *= 0.7f;
                vz *= 0.7f;
                
                // Create light sphere on impact
                if (impacto > 0.05f) {
                    // Light sphere will be created externally
                }
                
                if (Math.abs(vy) < 0.005f) activa = false;
            }
            
            // Remove old bullets
            if (tiempoVida > 15f) activa = false;
        }
    }
    
    private static class Particle {
        float x, y, z;
        float vx, vy, vz;
        float vida = 1f;
        float[] color = new float[3];
        
        Particle(float x, float y, float z, float r, float g, float b) {
            this.x = x; this.y = y; this.z = z;
            this.color[0] = r; this.color[1] = g; this.color[2] = b;
            this.vx = (float)(Math.random() - 0.5) * 0.01f;
            this.vy = (float)Math.random() * 0.02f;
            this.vz = (float)(Math.random() - 0.5) * 0.01f;
        }
        
        void actualizar() {
            x += vx; y += vy; z += vz;
            vida -= 0.01f;
            vy -= 0.0005f; // Gravity for smoke
        }
    }
    
    private static class LightSphere {
        float x, y, z;
        float vida = 1f;
        float[] color = new float[3];
        float tamano = 0.5f;
        
        LightSphere(float x, float y, float z, float r, float g, float b) {
            this.x = x; this.y = y; this.z = z;
            this.color[0] = r; this.color[1] = g; this.color[2] = b;
        }
        
        void actualizar() {
            vida -= 0.02f;
            tamano *= 0.95f;
        }
    }

    public CañonMondragon() {
        // Configurar listeners
        this.addGLEventListener(this);
        this.addKeyListener(this);
        this.addMouseListener(this);
        this.addMouseMotionListener(this);
        this.addMouseWheelListener(this);
        this.setFocusable(true);
        
        // Pedir foco para recibir teclado al mostrarse
        this.addHierarchyListener(e -> {
            if (isShowing()) requestFocusInWindow();
        });
    }

    // ---------------- GLEventListener ----------------
    @Override
    public void init(GLAutoDrawable drawable) {
        GL2 gl = drawable.getGL().getGL2();

        // Estado GL básico
        gl.glClearColor(0.05f, 0.08f, 0.12f, 1f); // Dark blue sky
        gl.glEnable(GL.GL_DEPTH_TEST);
        gl.glDepthFunc(GL.GL_LEQUAL);
        gl.glShadeModel(GL2.GL_SMOOTH);
        gl.glEnable(GL2.GL_NORMALIZE);
        gl.glEnable(GL2.GL_BLEND);
        gl.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);

        // Iluminación mejorada
        gl.glEnable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_LIGHT0);
        gl.glEnable(GL2.GL_LIGHT1);
        gl.glEnable(GL2.GL_LIGHT2);

        // Luz principal (sol)
        float[] ambient0 = {0.1f, 0.1f, 0.1f, 1f};
        float[] diffuse0 = {0.9f, 0.9f, 0.8f, 1f};
        float[] spec0 = {1f, 1f, 1f, 1f};
        float[] pos0 = {10f, 20f, 10f, 1f};
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_AMBIENT, ambient0, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_DIFFUSE, diffuse0, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_SPECULAR, spec0, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_POSITION, pos0, 0);

        // Luz de relleno
        float[] ambient1 = {0.05f, 0.05f, 0.08f, 1f};
        float[] diffuse1 = {0.4f, 0.4f, 0.5f, 1f};
        float[] pos1 = {-10f, 10f, -10f, 1f};
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_AMBIENT, ambient1, 0);
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_DIFFUSE, diffuse1, 0);
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_SPECULAR, spec0, 0);
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_POSITION, pos1, 0);
        
        // Luz de la esfera móvil - LIGHT2 (se actualizará en display)
        float[] ambient2 = {0.05f, 0.05f, 0.05f, 1f};
        float[] diffuse2 = {1.0f, 0.8f, 0.2f, 1f}; // Color inicial
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_AMBIENT, ambient2, 0);
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_DIFFUSE, diffuse2, 0);
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_SPECULAR, spec0, 0);

        // Configurar atenuación para luz puntual
        gl.glLightf(GL2.GL_LIGHT2, GL2.GL_CONSTANT_ATTENUATION, 0.5f);
        gl.glLightf(GL2.GL_LIGHT2, GL2.GL_LINEAR_ATTENUATION, 0.05f);
        gl.glLightf(GL2.GL_LIGHT2, GL2.GL_QUADRATIC_ATTENUATION, 0.01f);
        
        // Cargar textura del suelo
        try {
            cargarTexturaSuelo(gl);
        } catch (Exception e) {
            System.err.println("Error al cargar textura: " + e.getMessage());
            texturaCargada = false;
        }

        // Iniciar animator
        FPSAnimator animator = new FPSAnimator(this, FPS, true);
        animator.start();
    }
    
    private void drawLightSphere(GL2 gl) {
        gl.glPushMatrix();
        gl.glTranslatef(lightSphereX, lightSphereY, lightSphereZ);

        // Si está seleccionada, hacerla parpadear
        float pulse = 1.0f;
        if (lightSphereSelected) {
            pulse = 1.0f + (float)Math.sin(System.currentTimeMillis() * 0.005) * 0.3f;
        }

        // Material de la esfera (con emisión para que brille)
        float[] emission = {
            lightSphereColor[0] * lightSphereIntensity,
            lightSphereColor[1] * lightSphereIntensity,
            lightSphereColor[2] * lightSphereIntensity,
            1.0f
        };

        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_EMISSION, emission, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, lightSphereColor, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, lightSphereColor, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, lightSphereColor, 0);
        gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 100f);

        // Dibujar esfera
        glut.glutSolidSphere(0.3f * pulse, 20, 20);

        // Dibujar anillos de luz (efecto de halo)
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_BLEND);
        gl.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE);

        for (int i = 1; i <= 3; i++) {
            float alpha = 0.3f / i;
            gl.glColor4f(lightSphereColor[0], lightSphereColor[1], lightSphereColor[2], alpha);

            gl.glPushMatrix();
            gl.glScalef(1.0f + i * 0.3f, 1.0f + i * 0.3f, 1.0f + i * 0.3f);
            glut.glutSolidSphere(0.3f, 16, 16);
            gl.glPopMatrix();
        }

        gl.glDisable(GL2.GL_BLEND);

        // Resetear emisión
        float[] noEmission = {0.0f, 0.0f, 0.0f, 1.0f};
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_EMISSION, noEmission, 0);
        gl.glEnable(GL2.GL_LIGHTING);

        // Dibujar ejes de referencia (opcional, para ver dirección)
        if (lightSphereSelected) {
            gl.glDisable(GL2.GL_LIGHTING);
            gl.glLineWidth(2f);

            gl.glBegin(GL2.GL_LINES);
            // Eje X (rojo)
            gl.glColor3f(1f, 0f, 0f);
            gl.glVertex3f(0, 0, 0);
            gl.glVertex3f(1f, 0, 0);
            // Eje Y (verde)
            gl.glColor3f(0f, 1f, 0f);
            gl.glVertex3f(0, 0, 0);
            gl.glVertex3f(0, 1f, 0);
            // Eje Z (azul)
            gl.glColor3f(0f, 0f, 1f);
            gl.glVertex3f(0, 0, 0);
            gl.glVertex3f(0, 0, 1f);
            gl.glEnd();

            gl.glEnable(GL2.GL_LIGHTING);
        }

        gl.glPopMatrix();
    }

    @Override
    public void dispose(GLAutoDrawable drawable) {}

    @Override
    public void reshape(GLAutoDrawable drawable, int x, int y, int width, int height) {
        GL2 gl = drawable.getGL().getGL2();
        if (height == 0) height = 1;
        float aspect = (float) width / height;
        gl.glViewport(0, 0, width, height);
        
        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glLoadIdentity();
        glu.gluPerspective(45.0, aspect, 0.1, 100.0);
        gl.glMatrixMode(GL2.GL_MODELVIEW);
    }

    @Override
    public void display(GLAutoDrawable drawable) {
        GL2 gl = drawable.getGL().getGL2();

        // Limpiar buffers
        gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);
        gl.glLoadIdentity();

        // Actualizar animaciones
        if (cannonRecoil > 0) {
            cannonRecoil -= 0.1f;
            if (cannonRecoil < 0) cannonRecoil = 0;
        }

        // Update particles and light spheres
        updateParticles();
        updateLightSpheres();

       float radH = (float)Math.toRadians(cannonAngleHorizontal + cameraAngleOffset);

        // Posición de la cámara:
        // - Detrás del cañón según su dirección + offset
        // - Con altura ajustable
        // - Con posible desplazamiento lateral

        float behindX = (float)(Math.sin(radH) * cameraDistanceBehind);
        float behindZ = (float)(Math.cos(radH) * cameraDistanceBehind);

        // También calculamos un vector perpendicular para el side offset
        float sideX = (float)(Math.cos(radH) * cameraSideOffset);
        float sideZ = -(float)(Math.sin(radH) * cameraSideOffset);

        // Posición final de la cámara
        float camPosX = cannonX - behindX + sideX;
        float camPosY = cannonY + cameraHeight;
        float camPosZ = cannonZ - behindZ + sideZ;

        // Punto al que mira (centro del cañón o ligeramente adelante)
        float lookAtX = cannonX + (float)(Math.sin(radH) * 2.0f);
        float lookAtY = cannonY + 1.5f;
        float lookAtZ = cannonZ + (float)(Math.cos(radH) * 2.0f);

        // Configurar cámara
        glu.gluLookAt(camPosX, camPosY, camPosZ,
                      lookAtX, lookAtY, lookAtZ,
                      0f, 1f, 0f);
        
            // CONFIGURAR LUZ DE LA ESFERA MÓVIL
        // ----------------------------
        float[] lightPos = {lightSphereX, lightSphereY, lightSphereZ, 1.0f};
        float[] lightColor = {
            lightSphereColor[0] * lightSphereIntensity,
            lightSphereColor[1] * lightSphereIntensity,
            lightSphereColor[2] * lightSphereIntensity,
            1.0f
        };

        // Actualizar posición y color de la luz
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_POSITION, lightPos, 0);
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_DIFFUSE, lightColor, 0);

        // Activar/desactivar luz según configuración
        if (activeLight == 2) {
            gl.glEnable(GL2.GL_LIGHT2);
        } else {
            gl.glDisable(GL2.GL_LIGHT2);
        }


        // Dibujar escena
        dibujarPiso(gl);
        drawCannon(gl);
        drawBullets(gl);
        drawParticles(gl);
        drawLightSpheres(gl);
        drawLightSphere(gl);
        drawUI(gl);

        gl.glFlush();
    }

    private void updateParticles() {
        for (int i = particulas.size() - 1; i >= 0; i--) {
            Particle p = particulas.get(i);
            p.actualizar();
            if (p.vida <= 0) {
                particulas.remove(i);
            }
        }
    }
    
    private void updateLightSpheres() {
        for (int i = esferasLuz.size() - 1; i >= 0; i--) {
            LightSphere ls = esferasLuz.get(i);
            ls.actualizar();
            if (ls.vida <= 0) {
                esferasLuz.remove(i);
            }
        }
    }

    // ---------------- Dibujo de objetos ----------------
    private void dibujarPiso(GL2 gl) {
    gl.glPushMatrix();
    
    int gridSize = 50;
    float tileSize = 2.0f; // Tamaño más grande para que se vea mejor la textura
    
    // Configurar textura si está cargada
    if (texturaCargada) {
        gl.glEnable(GL.GL_TEXTURE_2D);
        gl.glBindTexture(GL.GL_TEXTURE_2D, texturaSuelo);
        gl.glEnable(GL2.GL_LIGHTING); // Mantener iluminación con textura
    } else {
        gl.glDisable(GL2.GL_LIGHTING); // Sin textura, usar colores simples
    }
    
    // Configurar material si hay iluminación
    if (gl.glIsEnabled(GL2.GL_LIGHTING)) {
        float[] ambPiso = {0.8f, 0.8f, 0.8f, 1f};
        float[] diffPiso = {1f, 1f, 1f, 1f};
        float[] specPiso = {0.1f, 0.1f, 0.1f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, ambPiso, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, diffPiso, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, specPiso, 0);
        gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 5f);
    }
    
    gl.glBegin(GL2.GL_QUADS);
    for (int i = -gridSize; i < gridSize; i++) {
        for (int j = -gridSize; j < gridSize; j++) {
            
            float x1 = i * tileSize;
            float z1 = j * tileSize;
            float x2 = (i+1) * tileSize;
            float z2 = (j+1) * tileSize;
            
            // Coordenadas de textura
            float repeticion = 4.0f; // Cuántas veces se repite la textura en cada cuadrado
            float u1 = 0;
            float v1 = 0;
            float u2 = repeticion;
            float v2 = repeticion;
            
            // Normales (apuntando hacia arriba)
            gl.glNormal3f(0, 1, 0);
            
            // Vértice 1 (inferior izquierdo)
            if (texturaCargada) gl.glTexCoord2f(u1, v1);
            else gl.glColor3f(0.35f, 0.28f, 0.22f);
            gl.glVertex3f(x1, 0, z1);
            
            // Vértice 2 (inferior derecho)
            if (texturaCargada) gl.glTexCoord2f(u2, v1);
            else gl.glColor3f(0.4f, 0.32f, 0.25f);
            gl.glVertex3f(x2, 0, z1);
            
            // Vértice 3 (superior derecho)
            if (texturaCargada) gl.glTexCoord2f(u2, v2);
            else gl.glColor3f(0.3f, 0.24f, 0.18f);
            gl.glVertex3f(x2, 0, z2);
            
            // Vértice 4 (superior izquierdo)
            if (texturaCargada) gl.glTexCoord2f(u1, v2);
            else gl.glColor3f(0.4f, 0.32f, 0.25f);
            gl.glVertex3f(x1, 0, z2);
        }
    }
    gl.glEnd();
    
    // Desactivar textura si estaba activada
    if (texturaCargada) {
        gl.glDisable(GL.GL_TEXTURE_2D);
    } else {
        gl.glEnable(GL2.GL_LIGHTING);
    }
    
    gl.glPopMatrix();
}
    
    private void cargarTexturaSuelo(GL2 gl) throws Exception {
    // Ruta de la imagen - cambia esto por la ruta de tu textura
    // Por ejemplo: "src/texturas/suelo.jpg" o "C:/texturas/suelo.png"
    String rutaTextura = "C:\\Users\\pablo\\OneDrive\\Documentos\\NetBeansProjects\\ProyectoGraficacion\\src\\texturas\\suelo.jpg"; // O el nombre de tu archivo
    
    File archivo = new File(rutaTextura);
    if (!archivo.exists()) {
        throw new Exception("Archivo de textura no encontrado: " + rutaTextura);
    }
    
    BufferedImage imagen = ImageIO.read(archivo);
    
    // Generar ID de textura
    int[] texturaID = new int[1];
    gl.glGenTextures(1, texturaID, 0);
    texturaSuelo = texturaID[0];
    
    // Activar la textura
    gl.glBindTexture(GL.GL_TEXTURE_2D, texturaSuelo);
    
    // Configurar parámetros de la textura
    gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_REPEAT);
    gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_REPEAT);
    gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_LINEAR);
    gl.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, GL.GL_LINEAR);
    
    // Preparar datos de píxeles
    int width = imagen.getWidth();
    int height = imagen.getHeight();
    int[] pixeles = new int[width * height];
    imagen.getRGB(0, 0, width, height, pixeles, 0, width);
    
    // Convertir a bytes (RGBA)
    ByteBuffer buffer = ByteBuffer.allocateDirect(width * height * 4);
    
    for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {
            int pixel = pixeles[y * width + x];
            buffer.put((byte) ((pixel >> 16) & 0xFF));   // Rojo
            buffer.put((byte) ((pixel >> 8) & 0xFF));    // Verde
            buffer.put((byte) (pixel & 0xFF));           // Azul
            buffer.put((byte) ((pixel >> 24) & 0xFF));   // Alpha
        }
    }
    buffer.flip();
    
    // Cargar la textura
    gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA, width, height, 0, 
                    GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, buffer);
    
    texturaCargada = true;
    System.out.println("Textura cargada exitosamente: " + rutaTextura);
}


    private void drawCannon(GL2 gl) {
        gl.glPushMatrix();
        // POSICIONAR EL CAÑÓN EN SU POSICIÓN ACTUAL (como carrito)
        gl.glTranslatef(cannonX, 0, cannonZ);

        // APLICAR RETROCESO
        float recoilOffset = cannonRecoil * 0.3f;

        // BASE GIRATORIA DEL CAÑÓN - 360° COMPLETOS
        gl.glRotatef(cannonAngleHorizontal, 0, 1, 0);

        // ¡IMPORTANTE! Rotación fija para que el cañón mire hacia +Z
        // El modelo original mira hacia +X, así que rotamos 90° para que mire hacia +Z
        gl.glRotatef(-90f, 0, 1, 0);

        // ----------------- BASE DEL CAÑÓN -----------------
        float[] ambBase = {0.15f, 0.12f, 0.1f, 1f};
        float[] diffBase = {0.35f, 0.28f, 0.22f, 1f};
        float[] specBase = {0.1f, 0.1f, 0.1f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, ambBase, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, diffBase, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, specBase, 0);
        gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 10f);

        // Plataforma base
        gl.glPushMatrix();
        gl.glTranslatef(0, 0.5f, 0);
        gl.glScalef(3.5f, 0.8f, 2.5f);
        glut.glutSolidCube(1f);
        gl.glPopMatrix();

        // Ruedas
        float[] ambRueda = {0.05f, 0.05f, 0.05f, 1f};
        float[] diffRueda = {0.1f, 0.1f, 0.1f, 1f};
        float[] specRueda = {0.2f, 0.2f, 0.2f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, ambRueda, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, diffRueda, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, specRueda, 0);
        gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 20f);

        // 4 ruedas (ajustadas para la nueva orientación)
        float[][] ruedasPos = {
            {1.3f, 0.4f, 1.3f}, {1.3f, 0.4f, -1.3f},   // Ruedas delanteras
            {-1.3f, 0.4f, 1.3f}, {-1.3f, 0.4f, -1.3f}  // Ruedas traseras
        };

        for (float[] pos : ruedasPos) {
            gl.glPushMatrix();
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            gl.glRotatef(90, 0, 0, 3);
            glut.glutSolidTorus(0.15f, 0.35f, 16, 16);
            gl.glPopMatrix();
        }

        // ----------------- ESTRUCTURA DEL CAÑÓN -----------------
        // Soporte vertical
        gl.glPushMatrix();
        gl.glTranslatef(0, 1.0f, 0);
        gl.glScalef(1.2f, 1.5f, 1.2f);
        glut.glutSolidCube(1f);
        gl.glPopMatrix();

        // Mecanismo de elevación
        gl.glPushMatrix();
        gl.glTranslatef(0, 1.8f, 0);
        gl.glRotatef(cannonAngleVertical, 0, 0, 1);

        // Brazo del cañón
        gl.glPushMatrix();
        gl.glTranslatef(-recoilOffset, 0, 0); // Aplicar retroceso

        // Cañón principal - ahora apunta hacia +Z (adelante)
        float[] ambCanon = {0.12f, 0.12f, 0.12f, 1f};
        float[] diffCanon = {0.25f, 0.25f, 0.25f, 1f};
        float[] specCanon = {0.6f, 0.6f, 0.6f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, ambCanon, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, diffCanon, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, specCanon, 0);
        gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 60f);

        // Cuerpo del cañón - gira 90° para que apunte hacia adelante (+Z)
        gl.glPushMatrix();
        gl.glTranslatef(-.2f, 0, 0);
        gl.glRotatef(90, 0, 1, 0); // Esta rotación hace que apunte hacia +Z
        glut.glutSolidCylinder(0.3f, 2.5f, 24, 12);
        gl.glPopMatrix();

        // Boca del cañón (ensanchada) - AHORA EN +Z
        gl.glPushMatrix();
        gl.glTranslatef(2.4f, 0, 0);
        gl.glRotatef(270, 0, 1, 0);
        glut.glutSolidCone(0.4f, 0.6f, 16, 8);
        gl.glPopMatrix();

        // Cámara de disparo (parte trasera más gruesa)
        float[] ambCamara = {0.18f, 0.15f, 0.12f, 1f};
        float[] diffCamara = {0.4f, 0.35f, 0.3f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, ambCamara, 0);
        gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, diffCamara, 0);

        gl.glPushMatrix();
        gl.glTranslatef(-0.5f, 0, 0);
        gl.glScalef(0.8f, 0.6f, 0.6f);
        glut.glutSolidCube(1f);
        gl.glPopMatrix();

        // Mecanismo de disparo
        gl.glPushMatrix();
        gl.glTranslatef(-0.7f, 0.2f, 0);
        gl.glScalef(0.3f, 0.2f, 0.4f);
        glut.glutSolidCube(1f);
        gl.glPopMatrix();

        // Fogonazo (si hay retroceso)
        if (cannonRecoil > 0.5f) {
            gl.glDisable(GL2.GL_LIGHTING);
            gl.glEnable(GL2.GL_BLEND);
            gl.glColor4f(1f, 0.7f, 0.2f, cannonRecoil);

            gl.glPushMatrix();
            gl.glTranslatef(2.9f, 0, 0); // Posición de la boca + un poco
            glut.glutSolidSphere(0.6f * cannonRecoil, 16, 16);
            gl.glPopMatrix();

            gl.glDisable(GL2.GL_BLEND);
            gl.glEnable(GL2.GL_LIGHTING);
        }

        gl.glPopMatrix(); // Fin del retroceso
        gl.glPopMatrix(); // Fin de la elevación
        gl.glPopMatrix(); // Fin de la rotación horizontal + fija
        gl.glPopMatrix(); // Fin de la traslación
    }
    
    private void drawBullets(GL2 gl) {
        for (Bala b : balas) {
            if (!b.activa) continue;
            b.actualizar();
            
            // Dibujar estela
            drawBulletTrail(gl, b);
            
            // Dibujar bala
            gl.glPushMatrix();
            gl.glTranslatef(b.x, b.y, b.z);
            
            // Material de la bala (hierro oscuro)
            float[] amb = {0.08f, 0.08f, 0.08f, 1f};
            float[] diff = {0.15f, 0.15f, 0.15f, 1f};
            float[] spec = {0.4f, 0.4f, 0.4f, 1f};
            gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, amb, 0);
            gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, diff, 0);
            gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, spec, 0);
            gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 50f);
            
            glut.glutSolidSphere(0.18f, 16, 16);
            
            // Detalles en la bala
            gl.glDisable(GL2.GL_LIGHTING);
            gl.glColor3f(0.1f, 0.1f, 0.1f);
            gl.glLineWidth(2f);
            
            // Líneas alrededor de la bala
            gl.glBegin(GL2.GL_LINES);
            for (int i = 0; i < 3; i++) {
                float angle = i * 120;
                float x1 = (float)Math.cos(Math.toRadians(angle)) * 0.18f;
                float z1 = (float)Math.sin(Math.toRadians(angle)) * 0.18f;
                float x2 = (float)Math.cos(Math.toRadians(angle + 180)) * 0.18f;
                float z2 = (float)Math.sin(Math.toRadians(angle + 180)) * 0.18f;
                gl.glVertex3f(x1, 0, z1);
                gl.glVertex3f(x2, 0, z2);
            }
            gl.glEnd();
            gl.glEnable(GL2.GL_LIGHTING);
            
            gl.glPopMatrix();
        }
    }
    
    private void drawBulletTrail(GL2 gl, Bala b) {
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_BLEND);
        gl.glLineWidth(2f);
        
        gl.glBegin(GL2.GL_LINE_STRIP);
        for (int i = 0; i < b.trail.length / 3; i++) {
            int idx = ((b.trailIndex / 3) + i) % (b.trail.length / 3);
            float alpha = 1.0f - (float)i / (b.trail.length / 3);
            gl.glColor4f(0.8f, 0.5f, 0.2f, alpha * 0.7f);
            gl.glVertex3f(b.trail[idx*3], b.trail[idx*3+1], b.trail[idx*3+2]);
        }
        gl.glEnd();
        
        gl.glDisable(GL2.GL_BLEND);
        gl.glEnable(GL2.GL_LIGHTING);
    }
    
    private void drawParticles(GL2 gl) {
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_BLEND);
        
        for (Particle p : particulas) {
            gl.glColor4f(p.color[0], p.color[1], p.color[2], p.vida);
            gl.glPushMatrix();
            gl.glTranslatef(p.x, p.y, p.z);
            glut.glutSolidSphere(0.08f, 8, 8);
            gl.glPopMatrix();
        }
        
        gl.glDisable(GL2.GL_BLEND);
        gl.glEnable(GL2.GL_LIGHTING);
    }
    
    private void drawLightSpheres(GL2 gl) {
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_BLEND);
        
        for (LightSphere ls : esferasLuz) {
            gl.glColor4f(ls.color[0], ls.color[1], ls.color[2], ls.vida * 0.7f);
            gl.glPushMatrix();
            gl.glTranslatef(ls.x, ls.y, ls.z);
            glut.glutSolidSphere(ls.tamano, 16, 16);
            gl.glPopMatrix();
        }
        
        gl.glDisable(GL2.GL_BLEND);
        gl.glEnable(GL2.GL_LIGHTING);
    }
    
    private void drawUI(GL2 gl) {
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glDisable(GL2.GL_DEPTH_TEST);

        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glPushMatrix();
        gl.glLoadIdentity();
        glu.gluOrtho2D(0, getWidth(), 0, getHeight());

        gl.glMatrixMode(GL2.GL_MODELVIEW);
        gl.glPushMatrix();
        gl.glLoadIdentity();

        // Información del cañón - MOSTRAR ÁNGULO NORMALIZADO (0-360)
        gl.glColor3f(1f, 1f, 1f);
        float anguloMostrar = cannonAngleHorizontal;
        if (anguloMostrar < 0) anguloMostrar += 360f;
        drawText(gl, String.format("CAÑON: Elevacion: %.1f° | Rotacion: %.1f°", 
            cannonAngleVertical, anguloMostrar), 20, getHeight() - 30, 0.2f);
        drawText(gl, String.format("BALAS: %d activas", balas.size()), 20, getHeight() - 60, 0.15f);

        // Controles - ACTUALIZAR DESCRIPCIÓN
        gl.glColor3f(0.8f, 1f, 0.8f);
        drawText(gl, "CONTROLES:", 20, 100, 0.15f);
        drawText(gl, "Z/X - Elevacion (0-80°) | A/D - Rotacion 360° | ESPACIO - Disparar", 20, 80, 0.12f);
        drawText(gl, "W/S - Manejar cañon | Click + arrastrar - Rotar camara | Rueda - Zoom", 20, 60, 0.12f);
        drawText(gl, "R - Reiniciar | C - Centrar camara", 20, 40, 0.12f);

        gl.glPopMatrix();
        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glPopMatrix();
        gl.glMatrixMode(GL2.GL_MODELVIEW);

        gl.glEnable(GL2.GL_DEPTH_TEST);
        gl.glEnable(GL2.GL_LIGHTING);
    }
    
    private void drawText(GL2 gl, String text, float x, float y, float scale) {
        gl.glPushMatrix();
        gl.glTranslatef(x, y, 0);
        gl.glScalef(scale, scale, 1);
        
        for (int i = 0; i < text.length(); i++) {
            glut.glutStrokeCharacter(GLUT.STROKE_ROMAN, text.charAt(i));
        }
        
        gl.glPopMatrix();
    }

    // ---------------- Disparo mejorado ----------------
    private void shoot() {
        // Calcular ángulos en radianes
        float radV = (float)Math.toRadians(cannonAngleVertical);
        float radH = (float)Math.toRadians(cannonAngleHorizontal);

        // Distancias del cañón (coinciden con drawCannon)
        float cannonLength = 2.6f; // Longitud del cañón
        float cannonBaseHeight = 1.8f; // Altura base del cañón

        // CALCULAR POSICIÓN DE LA BOCA:
        // 1. Vector desde el centro del cañón a la boca (local)
        //    Cuando rotación = 0°, el cañón apunta hacia +Z
        float localForward = cannonLength;

        // 2. Aplicar elevación (rotación vertical alrededor de X)
        float forwardWithElevation = (float)(Math.cos(radV) * localForward);
        float heightWithElevation = cannonBaseHeight + (float)(Math.sin(radV) * localForward);

        // 3. Aplicar rotación horizontal alrededor de Y
        float offsetX = (float)(Math.sin(radH) * forwardWithElevation);
        float offsetZ = (float)(Math.cos(radH) * forwardWithElevation);

        // 4. Posición mundial final
        float muzzleX = cannonX + offsetX;
        float muzzleY = heightWithElevation;
        float muzzleZ = cannonZ + offsetZ;

        // CALCULAR VELOCIDAD (misma dirección que la boca):
        float speed = 0.25f;

        // Vector dirección inicial: hacia adelante (0,0,1)
        // Rotar con elevación primero, luego con rotación horizontal
        float dirX = (float)(Math.sin(radH) * Math.cos(radV));
        float dirY = (float)Math.sin(radV);
        float dirZ = (float)(Math.cos(radH) * Math.cos(radV));

        float vx = dirX * speed;
        float vy = dirY * speed;
        float vz = dirZ * speed;

        // Crear bala
        balas.add(new Bala(muzzleX, muzzleY, muzzleZ, vx, vy, vz));

        // Efectos
        cannonRecoil = 1.0f;

        // Partículas de humo
        for (int i = 0; i < 10; i++) {
            particulas.add(new Particle(muzzleX, muzzleY, muzzleZ, 0.5f, 0.4f, 0.3f));
        }

        // Esfera de luz del fogonazo
        esferasLuz.add(new LightSphere(muzzleX, muzzleY, muzzleZ, 1f, 0.8f, 0.3f));
    }

    // ---------------- Teclado ----------------
    @Override
    public void keyPressed(KeyEvent e) {
        switch (e.getKeyCode()) {
            // ============================================
            // CONTROLES PRINCIPALES DEL CAÑÓN
            // ============================================
            case KeyEvent.VK_SPACE:
                shoot();
                break;

            // Elevación del cañón
            case KeyEvent.VK_Z:
                cannonAngleVertical += 2f;
                if (cannonAngleVertical > 80f) cannonAngleVertical = 80f;
                break;
            case KeyEvent.VK_X:
                cannonAngleVertical -= 2f;
                if (cannonAngleVertical < 0f) cannonAngleVertical = 0f;
                break;

            // Movimiento del cañón (WASD)
            case KeyEvent.VK_W:
                // Mover hacia adelante
                float radH = (float)Math.toRadians(cannonAngleHorizontal);
                cannonX += Math.sin(radH) * 0.5f;
                cannonZ += Math.cos(radH) * 0.5f;
                break;
            case KeyEvent.VK_S:
                // Mover hacia atrás
                radH = (float)Math.toRadians(cannonAngleHorizontal);
                cannonX -= Math.sin(radH) * 0.5f;
                cannonZ -= Math.cos(radH) * 0.5f;
                break;
            case KeyEvent.VK_A:
                // Strafe izquierda
                cannonAngleHorizontal += 3f;
                if (cannonAngleHorizontal > 360f) cannonAngleHorizontal -= 360f;
                break;
            case KeyEvent.VK_D:
                // Strafe derecha
                cannonAngleHorizontal -= 3f;
                if (cannonAngleHorizontal < -360f) cannonAngleHorizontal += 360f;
                break;
                

            // ============================================
            // CONTROLES DEL SISTEMA
            // ============================================
            case KeyEvent.VK_R:
                // Reiniciar simulación
                balas.clear();
                particulas.clear();
                esferasLuz.clear();
                cannonAngleVertical = 25f;
                cannonAngleHorizontal = 0f;
                cannonX = 0f;
                cannonZ = 0f;
                break;

            // ============================================
            // CONTROLES DE CÁMARA
            // ============================================
            case KeyEvent.VK_C:
                // Centrar/Resetear cámara
                resetCamera();
                break;

            // Movimiento de punto de mira (alternativo a mouse)
            case KeyEvent.VK_I:
                camY += 0.5f;
                break;
            case KeyEvent.VK_K:
                camY -= 0.5f;
                break;
            case KeyEvent.VK_J:
                camX -= 0.5f;
                break;
            case KeyEvent.VK_L:
                camX += 0.5f;
                break;
            case KeyEvent.VK_U:
                cameraDistanceBehind -= 0.5f;
                if (cameraDistanceBehind < 3f) cameraDistanceBehind = 3f;
                break;
            case KeyEvent.VK_O:
                cameraDistanceBehind += 0.5f;
                if (cameraDistanceBehind > 30f) cameraDistanceBehind = 30f;
                break;

            // ============================================
            // CONTROLES DE LA ESFERA DE LUZ
            // ============================================
            case KeyEvent.VK_T:
                // Seleccionar/deseleccionar esfera de luz (T de "Torch")
                lightSphereSelected = !lightSphereSelected;
                break;

            // Posicionamiento rápido de la esfera
            case KeyEvent.VK_HOME:
                // Resetear posición de la esfera de luz
                lightSphereX = 5.0f;
                lightSphereY = 3.0f;
                lightSphereZ = 5.0f;
                lightSphereIntensity = 1.0f;
                lightSphereColor = new float[]{1.0f, 0.8f, 0.2f, 1.0f};
                break;

            case KeyEvent.VK_END:
                // Poner esfera de luz frente al cañón
                radH = (float)Math.toRadians(cannonAngleHorizontal);
                lightSphereX = cannonX + (float)(Math.sin(radH) * 5.0f);
                lightSphereY = 3.0f;
                lightSphereZ = cannonZ + (float)(Math.cos(radH) * 5.0f);
                break;

            // Movimiento de la esfera (teclado numérico)
            case KeyEvent.VK_NUMPAD8:
            case KeyEvent.VK_UP:
                if (lightSphereSelected) {
                    lightSphereY += 0.5f;
                }
                break;
            case KeyEvent.VK_NUMPAD2:
            case KeyEvent.VK_DOWN:
                if (lightSphereSelected) {
                    lightSphereY -= 0.5f;
                }
                break;
            case KeyEvent.VK_NUMPAD4:
            case KeyEvent.VK_LEFT:
                if (lightSphereSelected) {
                    lightSphereX -= 0.5f;
                }
                break;
            case KeyEvent.VK_NUMPAD6:
            case KeyEvent.VK_RIGHT:
                if (lightSphereSelected) {
                    lightSphereX += 0.5f;
                }
                break;
            case KeyEvent.VK_NUMPAD7:
                if (lightSphereSelected) {
                    lightSphereZ -= 0.5f;
                }
                break;
            case KeyEvent.VK_NUMPAD9:
                if (lightSphereSelected) {
                    lightSphereZ += 0.5f;
                }
                break;

            // Movimiento de la esfera (teclas regulares - alternativa)
            case KeyEvent.VK_Y:
                if (lightSphereSelected) {
                    lightSphereZ -= 0.5f;
                }
                break;
            case KeyEvent.VK_H:
                if (lightSphereSelected) {
                    lightSphereX -= 0.5f;
                }
                break;
            case KeyEvent.VK_N:
                if (lightSphereSelected) {
                    lightSphereZ += 0.5f;
                }
                break;
            case KeyEvent.VK_B:
                if (lightSphereSelected) {
                    lightSphereX += 0.5f;
                }
                break;

            // Intensidad de la luz
            case KeyEvent.VK_ADD:
            case KeyEvent.VK_PLUS:
            case KeyEvent.VK_EQUALS:
                if (lightSphereSelected) {
                    lightSphereIntensity += 0.1f;
                    if (lightSphereIntensity > 2.0f) lightSphereIntensity = 2.0f;
                }
                break;
            case KeyEvent.VK_SUBTRACT:
            case KeyEvent.VK_MINUS:
                if (lightSphereSelected) {
                    lightSphereIntensity -= 0.1f;
                    if (lightSphereIntensity < 0.1f) lightSphereIntensity = 0.1f;
                }
                break;

            // Cambiar colores de la luz
            case KeyEvent.VK_F1:
                lightSphereColor = new float[]{1.0f, 0.8f, 0.2f, 1.0f}; // Amarillo/naranja
                break;
            case KeyEvent.VK_F2:
                lightSphereColor = new float[]{0.2f, 0.8f, 1.0f, 1.0f}; // Azul claro
                break;
            case KeyEvent.VK_F3:
                lightSphereColor = new float[]{1.0f, 0.2f, 0.2f, 1.0f}; // Rojo
                break;
            case KeyEvent.VK_F4:
                lightSphereColor = new float[]{0.2f, 1.0f, 0.2f, 1.0f}; // Verde
                break;
            case KeyEvent.VK_F5:
                lightSphereColor = new float[]{1.0f, 0.2f, 1.0f, 1.0f}; // Magenta
                break;
            case KeyEvent.VK_F6:
                lightSphereColor = new float[]{1.0f, 1.0f, 1.0f, 1.0f}; // Blanco
                break;
            case KeyEvent.VK_F7:
                lightSphereColor = new float[]{1.0f, 0.5f, 0.0f, 1.0f}; // Naranja
                break;
            case KeyEvent.VK_F8:
                lightSphereColor = new float[]{0.5f, 0.0f, 1.0f, 1.0f}; // Púrpura
                break;

            // Control de luces activas
            case KeyEvent.VK_0:
            case KeyEvent.VK_NUMPAD0:
                // Cambiar luz activa (0=sol, 1=relleno, 2=esfera)
                activeLight = (activeLight + 1) % 3;
                break;

            // Modo de disparo especial
            case KeyEvent.VK_F:
                // Disparo rápido
                shoot();
                break;

            // Guardar/recargar posición
            case KeyEvent.VK_G:
                // Guardar posición actual
                // (Podrías agregar variables para guardar posiciones)
                break;
            case KeyEvent.VK_M:
                // Recargar posición guardada
                break;

            // Pausar/continuar animación
            case KeyEvent.VK_P:
                // (Podrías agregar una variable boolean pausa)
                break;
        }
        repaint();
    }

    @Override public void keyReleased(KeyEvent e) {}
    @Override public void keyTyped(KeyEvent e) {}

    // ---------------- Mouse controls ----------------
    @Override
    public void mousePressed(MouseEvent e) {
        lastMouse = e.getPoint();

        // Doble click para seleccionar/deseleccionar esfera de luz
        if (e.getClickCount() == 2) {
            if (SwingUtilities.isLeftMouseButton(e)) {
                lightSphereSelected = !lightSphereSelected;
                repaint();
            }
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        lastMouse = null;
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (lastMouse != null) {
            Point current = e.getPoint();
            int dx = current.x - lastMouse.x;
            int dy = current.y - lastMouse.y;

            // ----------------------------
            // CONTROL DE LA ESFERA DE LUZ
            // ----------------------------
            if (lightSphereSelected) {
                if (SwingUtilities.isLeftMouseButton(e) && e.isShiftDown()) {
                    // Shift + Left drag: Mover esfera de luz en plano horizontal
                    float radH = (float)Math.toRadians(cameraAngleOffset);
                    lightSphereX -= (float)(Math.sin(radH) * dx * 0.05f);
                    lightSphereZ -= (float)(Math.cos(radH) * dx * 0.05f);
                    lightSphereY -= dy * 0.05f;

                    // Limitar altura mínima
                    if (lightSphereY < 0.5f) lightSphereY = 0.5f;
                    if (lightSphereY > 15.0f) lightSphereY = 15.0f;

                } else if (SwingUtilities.isRightMouseButton(e) && e.isShiftDown()) {
                    // Shift + Right drag: Rotar esfera alrededor del cañón
                    float angleChange = dx * 0.5f;
                    float distanceFromCannon = (float)Math.sqrt(
                        (lightSphereX - cannonX) * (lightSphereX - cannonX) + 
                        (lightSphereZ - cannonZ) * (lightSphereZ - cannonZ)
                    );

                    float currentAngle = (float)Math.atan2(lightSphereX - cannonX, lightSphereZ - cannonZ);
                    currentAngle += Math.toRadians(angleChange);

                    lightSphereX = cannonX + (float)(Math.sin(currentAngle) * distanceFromCannon);
                    lightSphereZ = cannonZ + (float)(Math.cos(currentAngle) * distanceFromCannon);
                    lightSphereY -= dy * 0.05f;

                } else if (SwingUtilities.isMiddleMouseButton(e)) {
                    // Middle drag: Cambiar intensidad
                    lightSphereIntensity -= dy * 0.01f;
                    if (lightSphereIntensity < 0.1f) lightSphereIntensity = 0.1f;
                    if (lightSphereIntensity > 2.0f) lightSphereIntensity = 2.0f;
                }
            }

            // ----------------------------
            // CONTROL DE LA CÁMARA (si no se está moviendo la esfera de luz)
            // ----------------------------
            else if (SwingUtilities.isLeftMouseButton(e)) {
                if (e.isAltDown()) {
                    // Alt + Left drag: Rotar el CAÑÓN (no la cámara)
                    cannonAngleHorizontal += dx * 0.5f;
                    // Normalizar ángulo
                    if (cannonAngleHorizontal < -360f) cannonAngleHorizontal += 360f;
                    if (cannonAngleHorizontal > 360f) cannonAngleHorizontal -= 360f;

                    // Alt + Left drag vertical: Elevación del cañón
                    cannonAngleVertical -= dy * 0.5f;
                    if (cannonAngleVertical > 80f) cannonAngleVertical = 80f;
                    if (cannonAngleVertical < 0f) cannonAngleVertical = 0f;

                } else {
                    // Left drag normal: Rotar VISTA alrededor del cañón
                    cameraAngleOffset += dx * 0.5f;

                    // Altura de la cámara
                    cameraHeight -= dy * 0.05f;
                    if (cameraHeight < 1.0f) cameraHeight = 1.0f;
                    if (cameraHeight > 10.0f) cameraHeight = 10.0f;
                }

            } else if (SwingUtilities.isRightMouseButton(e)) {
                // Right drag: Side offset y zoom
                cameraSideOffset += dx * 0.05f;
                cameraDistanceBehind -= dy * 0.1f;
                if (cameraDistanceBehind < 3.0f) cameraDistanceBehind = 3.0f;
                if (cameraDistanceBehind > 20.0f) cameraDistanceBehind = 20.0f;

            } else if (SwingUtilities.isMiddleMouseButton(e)) {
                // Middle drag: Mover punto de mira (sin cambiar posición cámara)
                float radH = (float)Math.toRadians(cannonAngleHorizontal + cameraAngleOffset);
                float forwardX = (float)Math.sin(radH);
                float forwardZ = (float)Math.cos(radH);
                float rightX = forwardZ;
                float rightZ = -forwardX;

                // Mover en plano local de la cámara
                camX += (-dx * rightX + dy * forwardX) * 0.01f;
                camZ += (-dx * rightZ + dy * forwardZ) * 0.01f;
            }

            lastMouse = current;
            repaint();
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {}

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        int notches = e.getWheelRotation();

        // ----------------------------
        // CONTROL DE LA ESFERA DE LUZ
        // ----------------------------
        if (lightSphereSelected) {
            if (e.isAltDown()) {
                // Alt + rueda: cambiar intensidad de la luz
                lightSphereIntensity -= notches * 0.1f;
                if (lightSphereIntensity < 0.1f) lightSphereIntensity = 0.1f;
                if (lightSphereIntensity > 2.0f) lightSphereIntensity = 2.0f;

            } else if (e.isControlDown()) {
                // Ctrl + rueda: cambiar tamaño de la esfera (visual)
                // Esto es solo visual, no afecta la iluminación
                // Podríamos agregar una variable para el tamaño visual si quieres

            } else if (e.isShiftDown()) {
                // Shift + rueda: acercar/alejar esfera del cañón
                float dx = lightSphereX - cannonX;
                float dz = lightSphereZ - cannonZ;
                float distance = (float)Math.sqrt(dx * dx + dz * dz);

                float directionX = dx / distance;
                float directionZ = dz / distance;

                float change = notches * 0.2f;
                lightSphereX += directionX * change;
                lightSphereZ += directionZ * change;

                // Limitar distancia mínima/máxima
                float newDistance = (float)Math.sqrt(
                    (lightSphereX - cannonX) * (lightSphereX - cannonX) + 
                    (lightSphereZ - cannonZ) * (lightSphereZ - cannonZ)
                );
                if (newDistance < 1.0f) {
                    lightSphereX = cannonX + directionX * 1.0f;
                    lightSphereZ = cannonZ + directionZ * 1.0f;
                }
                if (newDistance > 20.0f) {
                    lightSphereX = cannonX + directionX * 20.0f;
                    lightSphereZ = cannonZ + directionZ * 20.0f;
                }
            }
        }

        // ----------------------------
        // CONTROL DE LA CÁMARA (si no se está moviendo la esfera de luz)
        // ----------------------------
        else {
            if (e.isShiftDown()) {
                // Shift + rueda: ajustar altura de la cámara
                cameraHeight -= notches * 0.5f;
                if (cameraHeight < 1.0f) cameraHeight = 1.0f;
                if (cameraHeight > 10.0f) cameraHeight = 10.0f;

            } else if (e.isControlDown()) {
                // Ctrl + rueda: ajustar side offset
                cameraSideOffset += notches * 0.5f;

            } else if (e.isAltDown()) {
                // Alt + rueda: ajustar distancia de orbitación
                cameraDistanceBehind += notches * 0.5f;
                if (cameraDistanceBehind < 3.0f) cameraDistanceBehind = 3.0f;
                if (cameraDistanceBehind > 20.0f) cameraDistanceBehind = 20.0f;

            } else {
                // Rueda normal: zoom (distancia detrás del cañón)
                cameraDistanceBehind += notches * 0.5f;
                if (cameraDistanceBehind < 3.0f) cameraDistanceBehind = 3.0f;
                if (cameraDistanceBehind > 20.0f) cameraDistanceBehind = 20.0f;
            }
        }

        repaint();
    }

    private void resetCamera() {
    cameraDistanceBehind = 8.0f;
    cameraHeight = 3.0f;
    cameraSideOffset = 0f;
    cameraAngleOffset = 0f;
    camX = 0f;
    camY = 3f;
    cameraDistance = 15f;
    camRotX = 20f;
    camRotY = 0f;
}

    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}

    // ---------------- Main ----------------
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            CañonMondragon panel = new CañonMondragon();
            panel.setPreferredSize(new Dimension(1000, 700));

            JFrame frame = new JFrame("CAÑÓN DE GUERRA EPICO DESTRUCTOR DEL MAL 3D");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.getContentPane().add(panel, BorderLayout.CENTER);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            FPSAnimator animator = new FPSAnimator(panel, 60, true);
            animator.start();

            panel.requestFocusInWindow();
        });
    }
}