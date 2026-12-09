package colas;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

public final class Main extends JFrame {
    static final Color BG=new Color(13,22,37), PANEL=new Color(23,36,54), LINE=new Color(48,66,87), WHITE=new Color(235,244,255), MUTED=new Color(155,177,200), TEAL=new Color(49,214,181), BLUE=new Color(90,157,255), GOLD=new Color(255,191,85), RED=new Color(251,116,132);
    static final String[] MODELOS={"M/M/1  |  Un servidor", "M/M/c  |  Varios servidores", "M/M/1/K  |  Capacidad limitada", "M/M/c/K  |  Varios y capacidad limitada"};
    final JComboBox<String> modelo=new JComboBox<>(MODELOS);
    final JSpinner llegada=spin(2.4,0.1,30.0,0.1), servicio=spin(3.0,0.1,30.0,0.1), cantidad=new JSpinner(new SpinnerNumberModel(3,2,5,1)), capacidad=new JSpinner(new SpinnerNumberModel(8,1,40,1)), duracion=new JSpinner(new SpinnerNumberModel(60,1,600,5)), semilla=new JSpinner(new SpinnerNumberModel(42,0,Integer.MAX_VALUE,1));
    final JSlider velocidad=new JSlider(1,20,5);
    final JLabel estado=new JLabel("LISTO"), reloj=new JLabel("0.00 min"), info=new JLabel(" ");
    final JButton iniciar=new JButton("Iniciar"), pausa=new JButton("Pausar"), reiniciar=new JButton("Reiniciar"), exportar=new JButton("Exportar CSV");
    final JLabel[] valores=new JLabel[12];
    final DefaultTableModel tablaModelo=new DefaultTableModel(new String[]{"Cliente","Llegada","Inicio","Salida","Espera","Atención","Total","Estado"},0){public boolean isCellEditable(int r,int c){return false;}};
    final JTable tabla=new JTable(tablaModelo);
    final JTextArea resumen=new JTextArea();
    final Escena escena=new Escena(); final Grafica grafica=new Grafica();
    final javax.swing.Timer timer; Simulacion sim; boolean corriendo; double limite=60; int filasT,filasR; long ultimoNano; double siguienteMuestra; long ultimoReporte; final ArrayList<double[]> historial=new ArrayList<>();
    public Main(){
        super("QueueLab | Simulador de líneas de espera"); setDefaultCloseOperation(EXIT_ON_CLOSE); setMinimumSize(new Dimension(980,680)); setSize(1280,820); setLocationRelativeTo(null);
        JPanel raiz=new JPanel(new BorderLayout(12,12)); raiz.setBorder(new EmptyBorder(14,16,14,16)); raiz.setBackground(BG); setContentPane(raiz);
        JPanel norte=new JPanel(new BorderLayout(8,8)); norte.setOpaque(false);
        JPanel cab=new JPanel(new BorderLayout());cab.setOpaque(false); JLabel titulo=new JLabel("QueueLab  /  Líneas de espera");titulo.setFont(new Font("SansSerif",Font.BOLD,27));titulo.setForeground(WHITE);cab.add(titulo,BorderLayout.WEST);
        JLabel sub=new JLabel("SIMULACIÓN FIFO  ·  NACIMIENTO Y MUERTE");sub.setForeground(TEAL);cab.add(sub,BorderLayout.EAST);norte.add(cab,BorderLayout.NORTH);
        JPanel config=new JPanel(new FlowLayout(FlowLayout.LEFT,10,6));config.setBackground(PANEL);config.setBorder(new EmptyBorder(4,5,4,5));
        config.add(campo("Modelo",modelo));config.add(campo("λ llegadas/min",llegada));config.add(campo("μ atención/min",servicio));config.add(campo("Servidores",cantidad));config.add(campo("Capacidad K",capacidad));config.add(campo("Duración (min)",duracion));config.add(campo("Semilla",semilla));norte.add(config,BorderLayout.CENTER);
        JPanel barra=new JPanel(new FlowLayout(FlowLayout.LEFT,9,3));barra.setOpaque(false);
        for(JButton b:new JButton[]{iniciar,pausa,reiniciar,exportar}){b.setFocusPainted(false);barra.add(b);} iniciar.setBackground(TEAL);iniciar.setForeground(BG);velocidad.setOpaque(false);velocidad.setPreferredSize(new Dimension(130,30)); JLabel vel=new JLabel("Velocidad");vel.setForeground(MUTED);barra.add(vel);barra.add(velocidad);estado.setForeground(TEAL);reloj.setForeground(WHITE);barra.add(estado);barra.add(reloj);norte.add(barra,BorderLayout.SOUTH);raiz.add(norte,BorderLayout.NORTH);
        JTabbedPane tabs=new JTabbedPane(); JPanel vivo=new JPanel(new BorderLayout(10,10));vivo.setOpaque(false);
        JPanel centro=new JPanel(new BorderLayout(8,8));centro.setOpaque(false);centro.add(escena,BorderLayout.CENTER);grafica.setPreferredSize(new Dimension(600,160));centro.add(grafica,BorderLayout.SOUTH);vivo.add(centro,BorderLayout.CENTER);
        JPanel kpis=new JPanel(new GridLayout(6,2,7,7));kpis.setOpaque(false);kpis.setPreferredSize(new Dimension(310,0));
        String[] nombres={"Nacimientos (+)","Muertes (−)","En sistema N(t)","En espera","Rechazados","Ocupación real","Espera media Wq","Atención media","Tiempo total W","λ efectiva / min","Lq promedio","L promedio"};
        for(int i=0;i<nombres.length;i++){JPanel p=new JPanel(new BorderLayout());p.setBackground(PANEL);p.setBorder(new EmptyBorder(9,9,9,9));JLabel l=new JLabel(nombres[i]);l.setForeground(MUTED);l.setFont(new Font("SansSerif",0,11));p.add(l,BorderLayout.NORTH);valores[i]=new JLabel("—");valores[i].setFont(new Font("SansSerif",1,22));valores[i].setForeground(i==0?TEAL:i==1?BLUE:i==4?RED:WHITE);p.add(valores[i],BorderLayout.CENTER);kpis.add(p);}vivo.add(kpis,BorderLayout.EAST);
        tabs.addTab("  Simulación en vivo  ",vivo);
        JPanel report=new JPanel(new BorderLayout(8,8));report.setBorder(new EmptyBorder(8,8,8,8));report.setBackground(BG);resumen.setEditable(false);resumen.setFont(new Font("Monospaced",0,13));resumen.setBackground(PANEL);resumen.setForeground(WHITE);resumen.setRows(12);resumen.setBorder(new EmptyBorder(8,8,8,8));report.add(new JScrollPane(resumen),BorderLayout.NORTH);tabla.setRowHeight(24);tabla.setAutoCreateRowSorter(true);tabla.setFillsViewportHeight(true);report.add(new JScrollPane(tabla),BorderLayout.CENTER);tabs.addTab("  Reporte de tiempos  ",report);raiz.add(tabs,BorderLayout.CENTER);
        info.setForeground(MUTED);raiz.add(info,BorderLayout.SOUTH);
        modelo.addActionListener(e->actualizarModelo());cantidad.addChangeListener(e->actualizarModelo());
        iniciar.addActionListener(e->iniciar());pausa.addActionListener(e->pausar());reiniciar.addActionListener(e->reset());exportar.addActionListener(e->exportar());
        timer=new javax.swing.Timer(16,e->tick());timer.setCoalesce(true);actualizarModelo();reset();timer.start();
    }
    static JSpinner spin(double v,double min,double max,double step){JSpinner s=new JSpinner(new SpinnerNumberModel(v,min,max,step));s.setPreferredSize(new Dimension(75,27));return s;}
    JPanel campo(String n,JComponent c){JPanel p=new JPanel(new BorderLayout(2,4));p.setOpaque(false);JLabel l=new JLabel(n);l.setForeground(MUTED);l.setFont(new Font("SansSerif",0,11));p.add(l,BorderLayout.NORTH);p.add(c,BorderLayout.CENTER);return p;}
    int entero(JSpinner s){return ((Number)s.getValue()).intValue();} double numero(JSpinner s){return ((Number)s.getValue()).doubleValue();}
    int servidores(){return modelo.getSelectedIndex()%2==0?1:entero(cantidad);}
    void actualizarModelo(){boolean editable=sim==null; cantidad.setEnabled(editable&&modelo.getSelectedIndex()%2==1);capacidad.setEnabled(editable&&modelo.getSelectedIndex()>=2);int c=servidores();if(entero(capacidad)<c)capacidad.setValue(c);}
    void habilitar(boolean b){for(JComponent x:new JComponent[]{modelo,llegada,servicio,duracion,semilla})x.setEnabled(b);actualizarModelo();}
    void iniciar(){
        if(sim==null){try{for(JSpinner s:new JSpinner[]{llegada,servicio,cantidad,capacidad,duracion,semilla})s.commitEdit();int c=servidores(),k=modelo.getSelectedIndex()>=2?entero(capacidad):Integer.MAX_VALUE;sim=new Simulacion(numero(llegada),numero(servicio),c,k,entero(semilla));limite=numero(duracion);historial.add(new double[]{0,0,0});siguienteMuestra=.25;habilitar(false);actualizar();}catch(Exception ex){JOptionPane.showMessageDialog(this,"Revisa los parámetros: K debe ser mayor o igual a servidores.");return;}}
        if(sim.tiempo>=limite)return;corriendo=true;ultimoNano=System.nanoTime();estado.setText("EN MARCHA");iniciar.setEnabled(false);pausa.setEnabled(true);escena.repaint();
    }
    void pausar(){corriendo=false;estado.setText("PAUSADO");iniciar.setText("Continuar");iniciar.setEnabled(true);pausa.setEnabled(false);}
    void reset(){corriendo=false;sim=null;filasT=filasR=0;tablaModelo.setRowCount(0);historial.clear();escena.visuales.clear();escena.vistos.clear();ultimoReporte=0;escena.repaint();grafica.repaint();for(JLabel v:valores)v.setText("—");reloj.setText("0.00 min");estado.setText("LISTO");iniciar.setText("Iniciar");iniciar.setEnabled(true);pausa.setEnabled(false);exportar.setEnabled(false);habilitar(true);resumen.setText("Inicia una simulación para generar el reporte.\nLos tiempos se expresan en minutos.");info.setText("FIFO: primero en llegar, primero en atenderse. K incluye clientes en cola y en servicio.");}
    void tick(){long now=System.nanoTime();double dt=Math.min(.12,(now-ultimoNano)/1e9);ultimoNano=now;
        if(corriendo&&sim!=null){double hasta=Math.min(limite,sim.tiempo+dt*velocidad.getValue()*.35);while(siguienteMuestra<=hasta){sim.avanzar(siguienteMuestra);historial.add(new double[]{sim.tiempo,sim.sistema(),sim.cola.size()});siguienteMuestra+=.25;}sim.avanzar(hasta);escena.animar(dt);escena.repaint();if(now-ultimoReporte>150000000L||sim.tiempo>=limite){actualizar();ultimoReporte=now;}if(sim.tiempo>=limite){corriendo=false;estado.setText("FINALIZADO");iniciar.setEnabled(false);pausa.setEnabled(false);}}
        else if(sim==null)escena.repaint();else if(sim.tiempo>=limite){escena.animar(dt);escena.repaint();}
    }
    static String f(double x){return Double.isFinite(x)?String.format(Locale.US,"%.2f",x):"—";}
    void actualizar(){if(sim==null)return;reloj.setText(f(sim.tiempo)+" / "+f(limite)+" min");String[] a={""+sim.nacimientos,""+sim.muertes,""+sim.sistema(),""+sim.cola.size(),""+sim.rechazados.size(),f(100*sim.tasa(sim.areaOcupacion)/sim.c)+"%",f(sim.promedio(0)),f(sim.promedio(1)),f(sim.promedio(2)),f(sim.tasa(sim.nacimientos)),f(sim.tasa(sim.areaCola)),f(sim.tasa(sim.areaSistema))};for(int i=0;i<a.length;i++)valores[i].setText(a[i]);
        boolean cambio=false;while(filasT<sim.terminados.size()){Simulacion.Cliente x=sim.terminados.get(filasT++);tablaModelo.addRow(fila(x));cambio=true;}while(filasR<sim.rechazados.size()){tablaModelo.addRow(fila(sim.rechazados.get(filasR++)));cambio=true;}
        if(cambio||!resumen.hasFocus())resumen.setText(reporte());exportar.setEnabled(true);info.setText("λn = "+(sim.sistema()>=sim.k?"0 (lleno)":f(sim.lambda))+"/min   |   μn = "+f(sim.ocupados()*sim.mu)+"/min   |   ρ ofrecida = "+f(sim.intensidad())+"   |   "+(sim.k==Integer.MAX_VALUE&&sim.intensidad()>=1?"Sin equilibrio estacionario (ρ ≥ 1)":"Modelo de nacimiento y muerte"));escena.repaint();grafica.repaint();
    }
    Object[] fila(Simulacion.Cliente x){return new Object[]{x.id,f(x.llegada),x.inicio<0?"—":f(x.inicio),x.salida<0?"—":f(x.salida),x.inicio<0?"—":f(x.inicio-x.llegada),x.salida<0?"—":f(x.salida-x.inicio),x.salida<0?"—":f(x.salida-x.llegada),x.rechazado?"Rechazado":x.salida>=0?"Atendido":x.inicio>=0?"En servicio":"En cola"};}
    String reporte(){return "MODELO: "+MODELOS[modelo.getSelectedIndex()]+"   |   Reloj: "+f(sim.tiempo)+" min\n"+"λ = "+f(sim.lambda)+"   μ = "+f(sim.mu)+"   c = "+sim.c+"   K = "+(sim.k==Integer.MAX_VALUE?"infinita":sim.k)+"   ρ ofrecida = "+f(sim.intensidad())+"\n"+"Intentos: "+sim.intentos+"   Nacimientos: "+sim.nacimientos+"   Muertes: "+sim.muertes+"   Rechazados: "+sim.rechazados.size()+"   Pendientes: "+sim.sistema()+"\n"+"Wq (espera): "+f(sim.promedio(0))+"   Servicio: "+f(sim.promedio(1))+"   W (total): "+f(sim.promedio(2))+" min\n"+"Lq: "+f(sim.tasa(sim.areaCola))+"   L: "+f(sim.tasa(sim.areaSistema))+"   Utilización: "+f(100*sim.tasa(sim.areaOcupacion)/sim.c)+"%\n"+"λ efectiva: "+f(sim.tasa(sim.nacimientos))+"   Tasa de salida: "+f(sim.tasa(sim.muertes))+"   Bloqueo: "+f(100*sim.bloqueo())+"%\n"+"Balance N(t) = nacimientos - muertes = "+(sim.nacimientos-sim.muertes)+"\n"+"Tasas instantáneas: λn = "+f(sim.sistema()>=sim.k?0:sim.lambda)+"   μn = "+f(sim.ocupados()*sim.mu)+" /min\n"+"Promedios de tiempos: solo clientes completados; L/Lq y ocupación: ponderados por tiempo.\n"+"La tabla muestra atendidos y rechazados; el CSV incluye también clientes pendientes.";}
    void exportar(){if(sim==null)return;JFileChooser fc=new JFileChooser();fc.setSelectedFile(new File("reporte_colas.csv"));if(fc.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;File file=fc.getSelectedFile();if(!file.getName().toLowerCase().endsWith(".csv"))file=new File(file.getParentFile(),file.getName()+".csv");if(file.exists()&&JOptionPane.showConfirmDialog(this,"¿Reemplazar archivo?","Confirmar",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        try(PrintWriter p=new PrintWriter(new OutputStreamWriter(new FileOutputStream(file),StandardCharsets.UTF_8))){p.print('\ufeff');p.println("Indicador,Valor");for(String line:reporte().split("\n"))p.println("\""+line.replace("\"","\"\"")+"\"");p.println();p.println("Cliente,Llegada,Inicio,Salida,Espera,Atencion,Total,Estado");for(Simulacion.Cliente x:sim.todos){Object[] a=fila(x);for(int i=0;i<a.length;i++){if(i>0)p.print(',');p.print(a[i].equals("—")?"":a[i]);}p.println();}if(p.checkError())throw new IOException("Error de escritura");JOptionPane.showMessageDialog(this,"Reporte guardado en:\n"+file.getAbsolutePath());}catch(IOException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Error",JOptionPane.ERROR_MESSAGE);}}
    final class Escena extends JPanel {
        final LinkedHashMap<Integer,Visual> visuales=new LinkedHashMap<>(); final HashSet<Integer> vistos=new HashSet<>();
        Escena(){setBackground(PANEL);setPreferredSize(new Dimension(610,340));}
        class Visual {double x,y,tx,ty,alpha=1;int fase;boolean fuera;final int id;Visual(int id,double x,double y){this.id=id;this.x=x;this.y=y;}}
        double sy(int i,int c){return 82+(i+.5)*(224.0/c);}
        Visual visual(Simulacion.Cliente x){Visual v=visuales.get(x.id);if(v==null){v=new Visual(x.id,35,192);visuales.put(x.id,v);vistos.add(x.id);}return v;}
        void animar(double dt){if(sim==null)return;
            for(Visual v:visuales.values())v.fuera=true;
            int j=0;for(Simulacion.Cliente x:sim.cola){if(j>=10)break;Visual v=visual(x);v.fuera=false;v.fase=0;v.tx=330-j*27;v.ty=192;j++;}
            for(int i=0;i<sim.c;i++){Simulacion.Cliente x=sim.servidores[i];if(x!=null){Visual v=visual(x);v.fuera=false;v.fase=1;v.tx=446;v.ty=sy(i,sim.c);}}
            // Captura también clientes que llegan y salen entre dos cuadros.
            int desde=Math.max(0,sim.todos.size()-60);for(int i=desde;i<sim.todos.size();i++){Simulacion.Cliente x=sim.todos.get(i);if(!vistos.contains(x.id)&&((x.rechazado&&sim.tiempo-x.llegada<.20)||(x.salida>=0&&sim.tiempo-x.salida<.20))){Visual v=visual(x);v.fuera=true;if(x.salida>=0){v.x=446;v.y=sy(x.servidor,sim.c);v.fase=1;}}}
            Iterator<Visual> it=visuales.values().iterator();while(it.hasNext()){Visual v=it.next();if(v.fuera){Simulacion.Cliente x=sim.todos.get(v.id-1);v.fase=x.rechazado?3:2;v.tx=x.rechazado?40:660;v.ty=x.rechazado?282:v.y;v.alpha-=dt*.9;if(v.alpha<=0){it.remove();continue;}}double ease=1-Math.exp(-dt*8);v.x+=(v.tx-v.x)*ease;v.y+=(v.ty-v.y)*ease;}
        }
        @Override protected void paintComponent(Graphics g0){super.paintComponent(g0);Graphics2D g=(Graphics2D)g0.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.scale(getWidth()/700.0,getHeight()/350.0);
            g.setPaint(new GradientPaint(0,0,new Color(29,47,68),700,350,PANEL));g.fillRect(0,0,700,350);g.setFont(new Font("SansSerif",Font.BOLD,18));g.setColor(WHITE);g.drawString("Flujo de clientes",18,28);g.setFont(new Font("SansSerif",0,11));g.setColor(MUTED);g.drawString("ENTRADA",20,64);g.drawString("FILA FIFO",143,64);g.drawString("SERVIDORES",400,64);g.drawString("SALIDA",614,64);
            g.setColor(new Color(15,26,41));g.fillRoundRect(15,153,353,77,18,18);g.fillRoundRect(594,82,89,224,18,18);g.setColor(LINE);g.drawRoundRect(15,153,353,77,18,18);g.drawRoundRect(594,82,89,224,18,18);
            g.setColor(LINE);g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND,1,new float[]{5,6},0));g.drawLine(30,192,374,192);int c=sim==null?servidores():sim.c;
            for(int i=0;i<c;i++){double y=sy(i,c);g.setColor(LINE);g.draw(new Line2D.Double(365,192,391,y));g.draw(new Line2D.Double(550,y,638,y));}g.setStroke(new BasicStroke(1));
            for(int i=0;i<c;i++){int y=(int)sy(i,c);boolean busy=sim!=null&&sim.servidores[i]!=null;int h=Math.min(38,210/c);g.setColor(busy?new Color(25,75,76):new Color(37,53,72));g.fillRoundRect(390,y-h/2,164,h,12,12);g.setColor(busy?TEAL:LINE);g.drawRoundRect(390,y-h/2,164,h,12,12);g.setFont(new Font("SansSerif",1,10));g.drawString("S"+(i+1),400,y-3);g.setFont(new Font("SansSerif",0,10));g.drawString(busy?"ATENDIENDO":"LIBRE",467,y-3);g.setColor(BG);g.fillRoundRect(468,y+3,77,5,5,5);if(busy){Simulacion.Cliente x=sim.servidores[i];double prog=(sim.tiempo-x.inicio)/(sim.fin[i]-x.inicio);g.setColor(TEAL);g.fillRoundRect(468,y+3,(int)(77*Math.max(0,Math.min(1,prog))),5,5,5);}}
            g.setColor(TEAL);g.setFont(new Font("SansSerif",1,13));g.drawString("+",31,145);g.setColor(BLUE);g.drawString("−",632,75);g.setColor(RED);g.setFont(new Font("SansSerif",0,10));g.drawString("RECHAZO / SISTEMA LLENO",19,307);
            if(sim!=null){g.setColor(MUTED);g.drawString("En fila: "+sim.cola.size()+(sim.cola.size()>10?"  (10 posiciones visibles)":""),145,244);g.drawString("Atendidos: "+sim.muertes,598,321);double age=sim.tiempo-sim.ultimoEvento;if(sim.intentos>0&&age<.65){g.setColor(sim.ultimoTipo==1?TEAL:sim.ultimoTipo==2?BLUE:RED);g.setFont(new Font("SansSerif",1,12));g.drawString(sim.ultimoTipo==1?"+1 NACIMIENTO":sim.ultimoTipo==2?"−1 MUERTE":"LLEGADA RECHAZADA",490,29);}}
            for(Visual v:visuales.values()){if(v.fase==0&&v.ty>200)continue;g.setComposite(AlphaComposite.SrcOver.derive((float)Math.max(0,Math.min(1,v.alpha))));Color color=v.fase==0?GOLD:v.fase==1?TEAL:v.fase==2?BLUE:RED;int x=(int)v.x,y=(int)v.y;g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),40));g.fillOval(x-15,y-15,30,30);g.setColor(color);g.fillOval(x-11,y-11,22,22);g.setColor(BG);g.setFont(new Font("SansSerif",1,v.id>99?7:9));String s=""+v.id;g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y+3);}
            g.setComposite(AlphaComposite.SrcOver);g.setFont(new Font("SansSerif",0,11));int xx=20;for(int i=0;i<4;i++){g.setColor(new Color[]{GOLD,TEAL,BLUE,RED}[i]);g.fillOval(xx,329,9,9);g.setColor(MUTED);g.drawString(new String[]{"En espera","En atención","Atendido","Rechazado"}[i],xx+13,337);xx+=120;}g.dispose();
        }
    }
    final class Grafica extends JPanel {
        Grafica(){setBackground(PANEL);}
        @Override protected void paintComponent(Graphics gg){super.paintComponent(gg);Graphics2D g=(Graphics2D)gg.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);int w=getWidth(),h=getHeight();g.setColor(WHITE);g.setFont(new Font("SansSerif",1,13));g.drawString("Evolución del proceso de nacimiento y muerte",12,19);int left=34,right=w-20,top=31,bottom=h-24;double max=4,end=sim==null?60:Math.max(1,sim.tiempo);for(double[] v:historial)max=Math.max(max,v[1]);max=Math.ceil(max/4)*4;g.setFont(new Font("SansSerif",0,10));for(int i=0;i<=4;i++){int y=bottom-(bottom-top)*i/4;g.setColor(LINE);g.drawLine(left,y,right,y);g.setColor(MUTED);g.drawString(""+(int)(max*i/4),5,y+4);}for(int i=0;i<=4;i++){int x=left+(right-left)*i/4;g.setColor(MUTED);g.drawString(f(end*i/4),x-8,h-7);}for(int serie=1;serie<=2;serie++){g.setColor(serie==1?TEAL:GOLD);g.setStroke(new BasicStroke(2));Path2D p=new Path2D.Double();boolean first=true;double prevY=0;for(double[] v:historial){double x=left+(right-left)*v[0]/end,y=bottom-(bottom-top)*v[serie]/max;if(first){p.moveTo(x,y);first=false;}else{p.lineTo(x,prevY);p.lineTo(x,y);}prevY=y;}g.draw(p);}g.setColor(TEAL);g.drawString("N(t) sistema",Math.max(5,w-180),19);g.setColor(GOLD);g.drawString("Cola",Math.max(5,w-65),19);g.dispose();}
    }
    public static void main(String[] args){SwingUtilities.invokeLater(()->{try{UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());}catch(Exception ignored){}new Main().setVisible(true);});}
}
