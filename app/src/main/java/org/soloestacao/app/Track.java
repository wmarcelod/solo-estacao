package org.soloestacao.app;

/** Recent local ground track, in RAM. Home is set only by MAVLink HOME_POSITION. */
final class Track {
    static final int CAP=180;
    final double[] lats=new double[CAP],lons=new double[CAP];
    int used,next; long at=-1;
    boolean home; double homeLat,homeLon;
    void reset(){used=next=0;at=-1;home=false;}
    static boolean valid(double lat,double lon){return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180;}
    void home(double lat,double lon){if(valid(lat,lon)){home=true;homeLat=lat;homeLon=lon;}}
    void point(double lat,double lon,long now){
        if(!valid(lat,lon) || (at>=0 && now-at<900))return;
        at=now;int last=(next+CAP-1)%CAP;
        if(used>0 && distance(lats[last],lons[last],lat,lon)<.4)return;
        lats[next]=lat;lons[next]=lon;next=(next+1)%CAP;used=Math.min(CAP,used+1);
    }
    int i(int order){return (next+CAP-used+order)%CAP;}
    static double delta(double deg){return (deg+540)%360-180;}
    static double east(double lat,double lon,double refLat,double refLon){return 6371000*Math.toRadians(delta(lon-refLon))*Math.cos(Math.toRadians((lat+refLat)/2));}
    static double north(double lat,double refLat){return 6371000*Math.toRadians(lat-refLat);}
    static double distance(double a,double b,double c,double d){
        double s=Math.sin(Math.toRadians(c-a)/2),t=Math.sin(Math.toRadians(delta(d-b))/2);
        return 12742000*Math.asin(Math.min(1,Math.sqrt(s*s+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(c))*t*t)));
    }
}