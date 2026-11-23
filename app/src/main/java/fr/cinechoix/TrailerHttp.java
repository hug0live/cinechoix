package fr.cinechoix;

import java.io.IOException;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

final class TrailerHttp {
    static final OkHttpClient CLIENT=new OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .addInterceptor(TrailerHttp::open).build();

    private static Response open(Interceptor.Chain chain)throws IOException{
        Request request=chain.request();
        for(int redirects=0;redirects<=5;redirects++){
            if(!TrailerStreams.mediaUrl(request.url().toString()))throw new IOException("Adresse vidéo refusée.");
            Response response=chain.proceed(request);
            String location=response.header("Location");
            if(!response.isRedirect() || location==null)return response;
            HttpUrl next=request.url().resolve(location);
            response.close();
            if(next==null)throw new IOException("Redirection vidéo invalide.");
            request=request.newBuilder().url(next).build();
        }
        throw new IOException("Trop de redirections vidéo.");
    }
}
