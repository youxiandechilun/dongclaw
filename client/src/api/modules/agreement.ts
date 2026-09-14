/* agreement 域真实接口：协议门禁与接受记录。 */

import type { AcceptAgreementRequest, AgreementVersionSummary, LegalDocument } from '../contract/settings'
import { agreementEndpoints } from '../endpoints'
import { request } from '../core/http'

export const getRequiredAgreements = (): Promise<readonly AgreementVersionSummary[]> =>
  request<readonly AgreementVersionSummary[]>(agreementEndpoints.requiredVersions)

export const getAgreementDocument = (documentKey: string): Promise<LegalDocument> =>
  request<LegalDocument>(agreementEndpoints.document(documentKey))

export const acceptAgreements = (body: AcceptAgreementRequest): Promise<void> =>
  request<void, AcceptAgreementRequest>(agreementEndpoints.accept, { method: 'POST', body })
