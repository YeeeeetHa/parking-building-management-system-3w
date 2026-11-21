/**
 * Helper to build URL-encoded form body and POST it to the given endpoint.
 * Standardizes the repetitive URLSearchParams + fetch pattern used in
 * virtually every admin page (8+ files).
 *
 * @param url The API endpoint.
 * @param data Key-value pairs to send as form body.
 * @returns Parsed JSON response.
 */
export async function postForm<T = any>(
  url: string,
  data: Record<string, string>,
): Promise<T> {
  const body = new URLSearchParams();
  for (const [key, value] of Object.entries(data)) {
    body.append(key, value ?? "");
  }

  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: body.toString(),
    credentials: "same-origin",
  });

  const contentType = res.headers.get("content-type") || "";
  if (contentType.includes("application/json")) {
    const json = await res.json();
    if (!res.ok) {
      throw new Error(
        (json as any).message || `Request failed with status ${res.status}`,
      );
    }
    return json as T;
  }

  if (!res.ok) {
    throw new Error(`Request failed with status ${res.status}`);
  }

  return (await res.text()) as unknown as T;
}
