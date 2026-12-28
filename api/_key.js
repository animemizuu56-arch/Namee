import { createHash } from "node:crypto";
/* one reminder slot per device and task; the stored value is the time it is still valid for */
export const slot = (endpoint, id) => "r:" + createHash("sha256").update(endpoint + "|" + id).digest("hex");
