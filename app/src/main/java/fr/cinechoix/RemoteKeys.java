package fr.cinechoix;
final class RemoteKeys {
    private int held=-1;
    void reset(){held=-1;}
    boolean down(int code,int repeat){
        if(repeat!=0 || held!=-1)return false;
        held=code;return true;
    }
    void up(int code){if(held==code)held=-1;}
}
