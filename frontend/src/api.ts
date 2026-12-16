export async function api<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, { ...init, credentials: "include" });
  const result = (await response.json()) as T & {
    error?: string;
    message?: string;
    fields?: Record<string, string>;
  };
  const fieldMessage = result.fields && Object.values(result.fields)[0];
  if (!response.ok) {
    throw new Error(fieldMessage ?? result.message ?? result.error ?? "The request failed. Please try again.");
  }
  return result;
}

export const money = (amount: number) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(amount);
