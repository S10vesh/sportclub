package ru.mirea.fitness.android.net;

import java.util.*;
import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;
import ru.mirea.fitness.android.model.ApiModels.*;

/** Exact server paths and payloads, including optimistic-lock versions and two-stage CSV import. */
public interface FitnessApi {
    @POST("auth/login") Call<AuthResponse> login(@Body LoginRequest request);
    @POST("auth/refresh") Call<AuthResponse> refresh(@Body RefreshRequest request);
    @POST("auth/logout") Call<Void> logout(@Body RefreshRequest request);
    @GET("auth/me") Call<CurrentUser> me();
    @POST("auth/password") Call<Void> password(@Body Map<String,Object> request);
    @POST("auth/register/send-code") Call<CodeSent> sendCode(@Body Map<String,Object> request);
    @POST("auth/register") Call<CurrentUser> register(@Body Map<String,Object> request);
    @GET("analytics/summary") Call<Analytics> analytics();
    @GET("bookings") Call<Page<Booking>> bookings(@QueryMap Map<String,String> query);
    @GET("bookings/{id}") Call<Booking> booking(@Path("id") String id);
    @POST("bookings") Call<Booking> createBooking(@Body Map<String,Object> request);
    @PUT("bookings/{id}") Call<Booking> updateBooking(@Path("id") String id,@Body Map<String,Object> request);
    @DELETE("bookings/{id}") Call<Booking> archive(@Path("id") String id,@Query("version") long version);
    @POST("bookings/{id}/restore") Call<Booking> restore(@Path("id") String id,@Body Map<String,Object> request);
    @DELETE("bookings/{id}/permanent") Call<Void> delete(@Path("id") String id,@Query("version") long version);
    @POST("bookings/bulk") Call<BulkResult> bulk(@Body Map<String,Object> request);
    @GET("bookings/{id}/notes") Call<List<Note>> notes(@Path("id") String id);
    @POST("bookings/{id}/notes") Call<Note> createNote(@Path("id") String id,@Body Map<String,Object> request);
    @PUT("bookings/{id}/notes/{note}") Call<Note> updateNote(@Path("id") String id,@Path("note") String note,@Body Map<String,Object> request);
    @DELETE("bookings/{id}/notes/{note}") Call<Void> deleteNote(@Path("id") String id,@Path("note") String note,@Query("version") long version);
    @Multipart @POST("bookings/import/preview") Call<CsvPreview> preview(@Query("mode") String mode,@Part MultipartBody.Part file);
    @POST("bookings/import/apply") Call<CsvResult> applyImport(@Body Map<String,Object> request);
    @Streaming @GET("bookings/export") Call<ResponseBody> export(@QueryMap Map<String,String> query);
    @GET("members") Call<List<Member>> members();
    @POST("members") Call<Member> createMember(@Body Map<String,Object> request);
    @PUT("members/{id}") Call<Member> updateMember(@Path("id") String id,@Body Map<String,Object> request);
    @GET("admin/users") Call<Page<CurrentUser>> users(@Query("page") int page,@Query("size") int size);
    @POST("admin/users") Call<CurrentUser> createUser(@Body Map<String,Object> request);
    @PUT("admin/users/{id}") Call<CurrentUser> updateUser(@Path("id") String id,@Body Map<String,Object> request);
    @POST("admin/users/{id}/reset-password") Call<CurrentUser> resetPassword(@Path("id") String id,@Body Map<String,Object> request);
    @GET("admin/audit") Call<Page<Audit>> audit(@Query("q") String q,@Query("page") int page,@Query("size") int size);
    @GET("client/catalog") Call<Catalog> catalog();
    @GET("client/memberships") Call<List<Membership>> memberships();
    @GET("client/orders") Call<Page<Order>> orders(@Query("page") int page,@Query("size") int size);
    @GET("admin/orders") Call<Page<Order>> sales(@Query("page") int page,@Query("size") int size);
    @POST("client/orders") Call<Order> purchase(@Body Map<String,Object> request);
    @GET("client/orders/{id}") Call<Order> order(@Path("id") String id);
    @POST("client/orders/{id}/checkout") Call<Order> checkout(@Path("id") String id);
    @POST("client/orders/{id}/refresh") Call<Order> refreshOrder(@Path("id") String id);
    @GET("client/orders/{id}/qr") Call<ResponseBody> qr(@Path("id") String id);
}
