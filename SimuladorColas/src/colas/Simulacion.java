package colas;

import java.util.*;

/** Simulacion de eventos discretos; el reloj visual no modifica los resultados. */
public final class Simulacion {
    public static final class Cliente {
        public final int id; public final double llegada; public double inicio = -1, salida = -1;
        public int servidor = -1; public boolean rechazado;
        Cliente(int id, double llegada) { this.id=id; this.llegada=llegada; }
    }
    public final double lambda, mu;
    public final int c, k;
    public final Random random;
    public final ArrayDeque<Cliente> cola = new ArrayDeque<>();
    public final Cliente[] servidores;
    public final double[] fin;
    public final List<Cliente> terminados = new ArrayList<>(), rechazados = new ArrayList<>();
    public final List<Cliente> todos = new ArrayList<>();
    public double tiempo, llegadaSiguiente, areaCola, areaSistema, areaOcupacion;
    public int intentos, nacimientos, muertes;
    public int ultimoTipo; public double ultimoEvento;
    public Simulacion(double lambda, double mu, int c, int k, long semilla) {
        if (!Double.isFinite(lambda) || !Double.isFinite(mu) || lambda<=0 || mu<=0 || c<1 || k<c) throw new IllegalArgumentException("Parametros invalidos");
        this.lambda=lambda; this.mu=mu; this.c=c; this.k=k; random=new Random(semilla);
        servidores=new Cliente[c]; fin=new double[c]; Arrays.fill(fin,Double.POSITIVE_INFINITY);
        llegadaSiguiente=exponencial(lambda);
    }
    private double exponencial(double tasa) { return -Math.log(1-random.nextDouble())/tasa; }
    public int ocupados(){ int n=0; for(Cliente x:servidores) if(x!=null)n++; return n; }
    public int sistema(){return cola.size()+ocupados();}
    private void avanzarReloj(double t){double d=t-tiempo; areaCola+=d*cola.size(); areaSistema+=d*sistema(); areaOcupacion+=d*ocupados(); tiempo=t;}
    private void atender(Cliente x, int i){x.inicio=tiempo; x.servidor=i; servidores[i]=x; fin[i]=tiempo+exponencial(mu);}
    public void avanzar(double hasta){
        if(hasta<tiempo) return;
        while(true){
            int i=0; for(int j=1;j<c;j++) if(fin[j]<fin[i])i=j;
            double siguiente=Math.min(llegadaSiguiente,fin[i]);
            if(siguiente>hasta)break;
            avanzarReloj(siguiente); ultimoEvento=tiempo;
            if(llegadaSiguiente<=fin[i]){
                intentos++; Cliente x=new Cliente(intentos,tiempo); todos.add(x); llegadaSiguiente=tiempo+exponencial(lambda);
                if(sistema()>=k){x.rechazado=true; rechazados.add(x); ultimoTipo=3;}
                else{ nacimientos++; ultimoTipo=1; int libre=-1; for(int j=0;j<c;j++) if(servidores[j]==null){libre=j;break;}
                    if(libre>=0)atender(x,libre);else cola.addLast(x); }
            }else{
                Cliente x=servidores[i]; x.salida=tiempo; terminados.add(x); muertes++; ultimoTipo=2;
                servidores[i]=null; fin[i]=Double.POSITIVE_INFINITY;
                if(!cola.isEmpty())atender(cola.removeFirst(),i);
            }
        }
        avanzarReloj(hasta);
    }
    public double promedio(int tipo){if(terminados.isEmpty())return Double.NaN;double s=0;for(Cliente x:terminados)s+=tipo==0?x.inicio-x.llegada:tipo==1?x.salida-x.inicio:x.salida-x.llegada;return s/terminados.size();}
    public double tasa(double n){return tiempo>0?n/tiempo:Double.NaN;}
    public double bloqueo(){return intentos>0?(double)rechazados.size()/intentos:Double.NaN;}
    public double intensidad(){return lambda/(c*mu);}
}
