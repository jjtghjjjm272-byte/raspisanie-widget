package ru.zvonok.app;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** L2-normalized per-word character n-grams, quantized linear SVM, trained by tools/train.py. */
final class IntentModel {
    final String[] labels;
    final float[] bias;
    final Map<String,byte[]> vocab=new HashMap<>();
    IntentModel(InputStream stream)throws IOException {
        try(DataInputStream d=new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)))){
            int n=d.readInt(),m=d.readInt();
            labels=new String[n];bias=new float[n];
            for(int i=0;i<n;i++){labels[i]=d.readUTF();bias[i]=d.readFloat();}
            for(int i=0;i<m;i++){String key=d.readUTF();byte[] w=new byte[n];d.readFully(w);vocab.put(key,w);}
        }
    }
    static class Prediction {
        final String label;final double margin,score;
        Prediction(String label,double margin,double score){this.label=label;this.margin=margin;this.score=score;}
        boolean sure(){return margin>=0.21&&score>-.40;}
    }
    Prediction classify(String s){
        Map<String,Integer> counts=new HashMap<>();
        for(String word:s.toLowerCase(Book.RU).replace('ё','е').split("[^а-яa-z0-9]+")){
            if(word.isEmpty())continue;
            String w=" "+word+" ";
            for(int n=2;n<=4;n++){
                int length=Math.min(w.length(),n);
                for(int i=0;i<=w.length()-length;i++){
                    String k=w.substring(i,i+length);
                    if(vocab.containsKey(k))counts.put(k,counts.getOrDefault(k,0)+1);
                }
                if(n>=w.length())break;
            }
        }
        double norm=0;
        double[] scores=new double[labels.length];
        for(Map.Entry<String,Integer> e:counts.entrySet()){
            byte[] weight=vocab.get(e.getKey());
            int count=e.getValue(); norm+=(double)count*count;
            for(int i=0;i<scores.length;i++)scores[i]+=count*weight[i];
        }
        if(norm==0)return new Prediction("unknown",0,-1);
        int best=0;double max=-Double.MAX_VALUE,runner=max;
        for(int i=0;i<scores.length;i++){
            double v=bias[i]+scores[i]/(56.0*Math.sqrt(norm));
            if(v>max){runner=max;max=v;best=i;}else if(v>runner)runner=v;
        }
        return new Prediction(labels[best],max-runner,max);
    }
}
