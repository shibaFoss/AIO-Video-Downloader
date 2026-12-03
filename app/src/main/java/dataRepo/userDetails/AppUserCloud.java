package dataRepo.userDetails;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;

import coreUtils.library.process.LoggerUtils;
import dataRepo.dbManager.PocketBaseClient;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Cloud repository client for synchronizing user data with a remote PocketBase
 * backend. This class extends {@link PocketBaseClient} and provides specialized
 * methods for performing CRUD operations on user records stored in the cloud.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Creates new user records via {@link #createUser(JSONObject)}.</li>
 * <li>Updates existing user records via {@link #updateUser(String, JSONObject)}
 *     and {@link #updateField(String, String, Object)}.</li>
 * <li>Uploads user profile photos via {@link #uploadUserPhoto(String, Bitmap)}.</li>
 * <li>Retrieves specific field values via {@link #getField(String, String)}.</li>
 * </ul>
 *
 * <p>The class uses the collection name defined in {@link AppUser#POCKETBASE_COLLECTION_NAME}
 * and follows the singleton or static utility pattern as implemented in the parent
 * {@link PocketBaseClient} class. All methods include error handling and return
 * {@code null} for failed operations rather than throwing exceptions.
 *
 * <p><strong>Network requirements:</strong>
 * Requires an active internet connection. Operations may block the calling thread;
 * invoke from a background thread (e.g., using {@link coreUtils.library.process.ThreadTask},
 * {@link java.util.concurrent.Executor}, or coroutines) to avoid blocking the UI thread.
 *
 * @see PocketBaseClient
 * @see AppUser
 * @see #createUser(JSONObject)
 * @see #updateUser(String, JSONObject)
 * @see #uploadUserPhoto(String, Bitmap)
 */
public final class AppUserCloud extends PocketBaseClient {
  private final LoggerUtils logger = LoggerUtils.from(getClass());

  /**
   * Returns the PocketBase collection name used for user records. This method
   * overrides the abstract method from the parent class and provides the specific
   * collection identifier defined in {@link AppUser#POCKETBASE_COLLECTION_NAME}.
   *
   * <p>The collection name is required for constructing API endpoints for CRUD
   * operations (create, read, update, delete) targeting user data on the PocketBase
   * server.
   *
   * @return The collection name string, always non-null. Matches the constant
   * defined in the {@link AppUser} entity class.
   * @see AppUser#POCKETBASE_COLLECTION_NAME
   * @see #getCollectionName()
   */
  @NonNull
  @Override
  protected String getCollectionName() {
    return AppUser.POCKETBASE_COLLECTION_NAME;
  }

  /**
   * Creates a new user record on the PocketBase server. This method delegates to
   * {@link PocketBaseClient#post(JSONObject)} to perform an HTTP POST request
   * to the collection's endpoint with the provided user data.
   *
   * <p><strong>Expected usage:</strong>
   * This method is typically called after app installation or first launch to
   * register the device with the backend. The {@code data} parameter should
   * include required fields such as device ID, installation timestamp, and any
   * initial user preferences.
   *
   * @param data A {@link JSONObject} containing the user data to be stored.
   *             Must not be null. Required fields should match the server's
   *             collection schema.
   * @return The parsed JSON response from the server containing the newly created
   * record (including the server-assigned ID and timestamps), or
   * {@code null} if the request failed (e.g., network error, duplicate
   * email, or server validation error).
   * @see #post(JSONObject)
   * @see #updateUser(String, JSONObject)
   */
  @Nullable
  public JSONObject createUser(@NonNull JSONObject data) {
    return post(data);
  }

  /**
   * Updates a user record on the PocketBase server by performing a PATCH request
   * with the provided JSON data. This method is a pass-through convenience wrapper
   * that delegates directly to {@link #patch(String, JSONObject)}.
   *
   * <p>Use this method when you need to update multiple fields simultaneously or
   * when you already have a constructed JSON object containing all changes.
   *
   * @param serverId The PocketBase record ID of the user to update. Must not be null.
   * @param data     A {@link JSONObject} containing the fields to update and their
   *                 new values. Must not be null.
   * @return The parsed JSON response from the server after a successful update,
   * or {@code null} if the request failed (e.g., network error,
   * authentication failure, or non-2xx HTTP response).
   * @see #patch(String, JSONObject)
   * @see #updateField(String, String, Object)
   */
  @Nullable
  public JSONObject updateUser(@NonNull String serverId,
                               @NonNull JSONObject data) {
    return patch(serverId, data);
  }

  /**
   * Updates a single field of a user record on the PocketBase server. This method
   * constructs a JSON object containing the specified field-value pair and delegates
   * to {@link #updateUser(String, JSONObject)}  for the actual network operation.
   *
   * <p><strong>Example usage:</strong>
   * <pre>
   * boolean success = pocketBaseRepo.updateField(userId, "username", "newUsername");
   * if (success) {
   *     // Field updated successfully
   * }
   * </pre>
   *
   * @param serverId The PocketBase record ID of the user to update. Must not be null.
   * @param field    The name of the field to update. Must not be null.
   * @param value    The new value to assign to the specified field. Must not be null.
   *                 The type should match the field's expected type on the server
   *                 (e.g., String, Integer, Boolean).
   * @return {@code true} if the update was successful (server responded with 2xx and
   * returned a non-null response), {@code false} otherwise.
   * @throws JSONException If constructing the JSON object fails (e.g., invalid value type).
   * @see #updateUser(String, JSONObject)
   * @see #patch(String, JSONObject)
   */
  public boolean updateField(@NonNull String serverId,
                             @NonNull String field,
                             @NonNull Object value) throws JSONException {
    JSONObject json = new JSONObject();
    json.put(field, value);
    return patch(serverId, json) != null;
  }

  /**
   * Constructs the full publicly accessible URL for a user's uploaded profile image
   * stored on the PocketBase server. The URL follows the PocketBase file serving
   * pattern: {@code /api/files/{collection}/{recordId}/{fileName}}.
   *
   * @param recordId The PocketBase record identifier of the user. Must not be null.
   * @param fileName The stored filename returned by the server after upload.
   *                 Must not be null.
   * @return The complete file URL as a non-null string.
   * @see #uploadUserPhoto(String, Bitmap)
   * @see AppUser#POCKETBASE_COLLECTION_NAME
   */
  @NonNull
  public String buildFileUrl(@NonNull String recordId,
                             @NonNull String fileName) {
    return API_ENDPOINT + "/api/files/" +
        AppUser.POCKETBASE_COLLECTION_NAME +
        "/" + recordId + "/" + fileName;
  }

  /**
   * Retrieves a specific field value from a user record by querying the PocketBase
   * server. This method executes a query with the given filter condition and returns
   * the value of the requested field from the first matching record.
   *
   * @param serverId The record ID of the target user. Used to build filter
   *                 condition: {@code "id='serverId'"}. Must not be null.
   * @param field    The name of the field to extract from the response JSON.
   *                 Must not be null.
   * @return The field value as an {@link Object} (type depends on the field),
   * or {@code null} if no matching record is found or the field is absent.
   * @see #query(String, String)
   */
  @Nullable
  public Object getField(@NonNull String serverId,
                         @NonNull String field) {
    JSONObject result = query("id='" + serverId + "'", field);
    return result != null ? result.opt(field) : null;
  }

  /**
   * Retrieves a complete user record from PocketBase by its server-assigned id.
   *
   * @param serverId  The PocketBase record id of the user to retrieve.
   *                  Must not be null.
   * @param userEmail An optional user email sent in the {@code X-User-Email} header
   *                  to authorize the query, or {@code null}.
   * @return A {@link JSONObject} representing the full user record, or {@code null}
   * if no record with the given id exists or the request failed.
   * @see #query(String, String, String)
   */
  @Nullable
  public JSONObject getUserById(@NonNull String serverId,
                                @Nullable String userEmail) {
    String safeServerId = sanitizeFilterValue(serverId);
    if (safeServerId == null) return null;
    return query("id='" + safeServerId + "'", null, userEmail);
  }

  /**
   * Deletes a user record from the PocketBase server. This method issues an HTTP
   * DELETE request to the record's endpoint. Used to clean up orphan records that
   * were created for guest devices before the user authenticated with an email.
   *
   * @param serverId The PocketBase record id of the user to delete.
   *                 Must not be null.
   * @return {@code true} if the server confirmed the deletion (2xx response),
   * {@code false} otherwise.
   */
  public boolean deleteUser(@NonNull String serverId) {
    try {
      Request request = new Request.Builder()
          .url(getRecordsUrl() + "/" + serverId)
          .delete()
          .build();
      try (Response response = httpClient.newCall(request).execute()) {
        if (!response.isSuccessful()) {
          logger.debug("Delete failed code=" + response.code());
          return false;
        }
        return true;
      }
    } catch (Exception error) {
      logger.error("User delete failed", error);
      return false;
    }
  }

  /**
   * Retrieves a complete user record from PocketBase by searching for a matching
   * email address. This method queries the PocketBase collection using the
   * {@code email} field as the filter criterion.
   *
   * <p>The returned {@link JSONObject} contains all fields of the matching user
   * record, including the server-assigned id, the email address and the
   * verification flag. If multiple records match the same email (which should
   * not occur under normal conditions), only the first result is returned.
   *
   * @param email The email address used to locate the user record.
   *              Must not be null.
   * @return A {@link JSONObject} representing the full user record, or {@code null}
   * if no record with the given email exists or the request failed.
   * @see #query(String, String, String)
   */
  @Nullable
  public JSONObject getUserByEmail(@NonNull String email) {
    String safeEmail = sanitizeFilterValue(email);
    if (safeEmail == null) return null;
    return query("email='" + safeEmail + "'",
        AppUser.POCKETBASE_EMAIL_LOOKUP_FIELDS, email);
  }

  /**
   * Uploads a user profile photo to the PocketBase server. This method compresses
   * the provided bitmap as a PNG image, constructs a multipart form-data request,
   * and sends a PATCH request to update the user record with the new photo.
   *
   * <p><strong>Upload flow:</strong>
   * The bitmap is compressed to PNG format with 100% quality, converted to a byte
   * array, and wrapped in a {@link RequestBody} with image/png media type. A multipart
   * body is built with the profile image field name from {@link AppUser} constants,
   * a timestamp-based filename, and the image body. On success, the server returns
   * the stored filename, which is used to construct the full accessible URL.
   *
   * <p><strong>Error handling:</strong>
   * Any exception during compression, request building, network I/O, or JSON parsing
   * is caught and logged. The method returns {@code null} for all failure cases,
   * including non-successful HTTP responses (e.g., 400, 401, 500).
   *
   * @param serverId The PocketBase record ID of the user to update. Must not be
   *                 {@code null} and must correspond to an existing user record.
   * @param bitmap   The user profile image as a {@link Bitmap}. Must not be
   *                 {@code null}. The bitmap is compressed to PNG format before upload.
   * @return The fully constructed URL to the uploaded profile image, or {@code null}
   * if the upload failed for any reason (network error, server rejection,
   * parsing failure, etc.).
   * @see #getRecordsUrl()
   * @see #buildFileUrl(String, String)
   * @see AppUser#POCKETBASE_REMOTE_PROFILE_IMAGE_FIELD
   */
  @Nullable
  public String uploadUserPhoto(@NonNull String serverId,
                                @NonNull Bitmap bitmap) {
    try {
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
      MediaType contentType = MediaType.parse("image/png");
      byte[] byteArray = output.toByteArray();
      RequestBody imageBody = RequestBody.create(byteArray, contentType);

      String profilePicField = AppUser.POCKETBASE_REMOTE_PROFILE_IMAGE_FIELD;
      String filename = "profile_" + System.currentTimeMillis() + ".png";
      MultipartBody multipart =
          new MultipartBody.Builder()
              .setType(MultipartBody.FORM)
              .addFormDataPart(profilePicField, filename, imageBody)
              .build();

      Request request = new Request.Builder()
          .url(getRecordsUrl() + "/" + serverId)
          .patch(multipart)
          .build();

      try (Response response = httpClient.newCall(request).execute()) {
        if (!response.isSuccessful()) {
          logger.debug("Upload failed code=" + response.code());
          return null;
        }

        String body = response.body().string();
        JSONObject json = new JSONObject(body);

        String fileName = json.getString(profilePicField);
        return buildFileUrl(serverId, fileName);
      }
    } catch (Exception error) {
      logger.error("Photo upload failed", error);
      return null;
    }
  }
}
