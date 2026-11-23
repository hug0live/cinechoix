package fr.cinechoix;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;
import static org.junit.Assert.*;

public class TrailerHttpTest {
    private Response request(String url,String redirect,List<String> visited)throws IOException{
        OkHttpClient client=TrailerHttp.CLIENT.newBuilder().addInterceptor(chain->{
            Request request=chain.request();
            visited.add(request.url().toString());
            Response.Builder response=new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .body(ResponseBody.create(null,new byte[0]));
            if(visited.size()==1 && redirect!=null)return response.code(302).message("Found").header("Location",redirect).build();
            return response.code(200).message("OK").build();
        }).build();
        return client.newCall(new Request.Builder().url(url).build()).execute();
    }

    @Test public void followsVideoRedirectsWithinTheAllowedHosts()throws IOException{
        List<String> visited=new ArrayList<>();
        try(Response response=request("https://rr1.googlevideo.com/media","https://rr2.googlevideo.com/media",visited)){
            assertEquals(200,response.code());
        }
        assertEquals(List.of("https://rr1.googlevideo.com/media","https://rr2.googlevideo.com/media"),visited);
    }

    @Test public void refusesUnapprovedDestinationsBeforeSendingTheRequest()throws IOException{
        List<String> visited=new ArrayList<>();
        try(Response ignored=request("https://example.invalid/media",null,visited)){fail("Hôte non autorisé");}
        catch(IOException expected){assertTrue(visited.isEmpty());}
        try(Response ignored=request("https://rr1.googlevideo.com/media","https://example.invalid/media",visited)){fail("Redirection non autorisée");}
        catch(IOException expected){assertEquals(List.of("https://rr1.googlevideo.com/media"),visited);}
    }
}
