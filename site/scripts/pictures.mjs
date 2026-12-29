/**
 * Waits until a picture can really be drawn. The browser rejects a single decode() while it is still
 * choosing or swapping the source, so try again for a while; a picture that never comes still fails.
 */
export async function decoded(picture, timeout = 10_000) {
  const end = Date.now() + timeout;
  for (;;) {
    try {
      return await picture.evaluate(async img => {
        img.loading = 'eager';
        await img.decode();
      });
    } catch (error) {
      if (Date.now() >= end) throw error;
      await new Promise(resolve => setTimeout(resolve, 100));
    }
  }
}
