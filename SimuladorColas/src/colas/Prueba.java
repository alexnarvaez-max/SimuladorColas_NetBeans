package colas;
public class Prueba {
    public static void main(String[] args){
        int[][] casos={{1,Integer.MAX_VALUE},{3,Integer.MAX_VALUE},{1,4},{3,5}};
        for(int[] m:casos){Simulacion s=new Simulacion(5,3,m[0],m[1],42);for(int i=1;i<=600;i++){s.avanzar(i*.1);if(s.sistema()!=s.nacimientos-s.muertes||s.sistema()>s.k||s.intentos!=s.nacimientos+s.rechazados.size()||s.ocupados()>s.c)throw new AssertionError("Balance incorrecto");}for(Simulacion.Cliente x:s.terminados)if(x.inicio<x.llegada||x.salida<x.inicio)throw new AssertionError("Tiempo incorrecto");System.out.println("OK: c="+m[0]+" K="+m[1]+" atendidos="+s.muertes+" rechazados="+s.rechazados.size());}
    }
}
