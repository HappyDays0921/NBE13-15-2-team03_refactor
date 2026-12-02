import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router-dom'
import { useAccommodationReservations } from '../../api/host.ts'
import { useReservation } from '../../api/reservations.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { Modal } from '../../components/Modal.tsx'
import { Pagination } from '../../components/Pagination.tsx'
import { Segmented } from '../../components/Segmented.tsx'
import { Select } from '../../components/Select.tsx'
import { formatDateTime, formatStay, nightsBetween } from '../../lib/dates.ts'
import {
  PAYMENT_BADGE,
  PAYMENT_METHOD_LABEL,
  RESERVATION_BADGE,
  formatPoint,
  formatWon,
  type ReservationStatus,
} from '../../lib/labels.ts'
import common from './Host.module.css'
import { AccommodationPicker, HostProblem } from './hostCommon.tsx'
import { useOwnedAccommodation } from './useOwnedAccommodation.ts'
import styles from './HostReservationsPage.module.css'

const PAGE_SIZE = 10
const OWNER_ERRORS = ['NOT_ACCOMMODATION_OWNER', 'FORBIDDEN', 'ACCOMMODATION_NOT_FOUND']

type Tab = 'ALL' | ReservationStatus

const TAB_LABEL: Record<Tab, string> = {
  ALL: '전체',
  PENDING: '결제 대기',
  CONFIRMED: '예약 확정',
  CANCELLED: '취소됨',
}

// 호스트 예약 현황 화면: 상태·객실 필터와 예약 목록
export function HostReservationsPage() {
  const { id = '' } = useParams()
  const [params, setParams] = useSearchParams()
  const statusParam = params.get('status')
  const tab: Tab = statusParam && statusParam in RESERVATION_BADGE ? (statusParam as ReservationStatus) : 'ALL'
  const roomId = Number(params.get('roomId')) || undefined
  const page = Math.max(0, Number(params.get('page')) || 0)
  const owned = useOwnedAccommodation(id)
  const { data, error, isPending } = useAccommodationReservations(id, tab === 'ALL' ? undefined : tab, roomId, page, PAGE_SIZE)
  const [opened, setOpened] = useState<number | null>(null)

  function move(nextTab: Tab, nextRoom: number | undefined, nextPage: number) {
    const next = new URLSearchParams()
    if (nextTab !== 'ALL') next.set('status', nextTab)
    if (nextRoom) next.set('roomId', String(nextRoom))
    if (nextPage > 0) next.set('page', String(nextPage))
    setParams(next)
  }

  const blocked = owned.denied || (error instanceof ApiError && OWNER_ERRORS.includes(error.code))
  const tabs = (Object.keys(TAB_LABEL) as Tab[]).map((value) => ({
    value,
    label: value === tab && data ? `${TAB_LABEL[value]} ${data.totalElements}` : TAB_LABEL[value],
  }))
  const rooms = owned.accommodation?.rooms.map((r) => ({ value: String(r.roomId), label: r.name })) ?? []

  return (
    <main className={common.main}>
      <div className={common.head} style={{ justifyContent: 'flex-start', gap: 16 }}>
        <h1>예약 현황</h1>
        <AccommodationPicker id={id} page="reservations" />
      </div>

      {blocked ? (
        <HostProblem error={error} denied={owned.denied} />
      ) : (
        <>
          <div className={styles.filters}>
            <Segmented label="예약 상태" options={tabs} value={tab} onChange={(next) => move(next, roomId, 0)} />
            <div className={styles.right}>
              <span>체크인 빠른 순</span>
              <Select
                aria-label="객실 필터"
                shape="pill"
                placeholder="전체 객실"
                options={rooms}
                value={roomId ? String(roomId) : ''}
                onChange={(e) => move(tab, Number(e.target.value) || undefined, 0)}
              />
            </div>
          </div>

          {error && <Alert>{error instanceof ApiError ? error.message : '예약을 불러오지 못했어요.'}</Alert>}

          {!error && (
            <div className={styles.card}>
              <div role="table" aria-label="예약 목록" className={styles.table}>
                <div role="row" className={styles.headRow}>
                  <span role="columnheader">예약번호</span>
                  <span role="columnheader">상태</span>
                  <span role="columnheader">객실</span>
                  <span role="columnheader">예약자</span>
                  <span role="columnheader">체크인 ~ 체크아웃</span>
                  <span role="columnheader">인원</span>
                  <span role="columnheader" className={styles.end}>
                    총 금액
                  </span>
                  <span role="columnheader" aria-label="상세" />
                </div>
                {data?.content.map((r) => (
                  <div key={r.reservationId} role="row" className={styles.row}>
                    <span role="cell" className={styles.mono}>
                      {r.reservationId}
                    </span>
                    <span role="cell">
                      <Badge tone={RESERVATION_BADGE[r.status].tone}>{RESERVATION_BADGE[r.status].label}</Badge>
                    </span>
                    <span role="cell" className={styles.room}>
                      {r.room.name}
                    </span>
                    <span role="cell">{r.guest.name}</span>
                    <span role="cell">
                      {formatStay(r.checkInDate, r.checkOutDate)} · {nightsBetween(r.checkInDate, r.checkOutDate)}박
                    </span>
                    <span role="cell">{r.guestCount}명</span>
                    <span role="cell" className={`${styles.end} ${styles.price}`}>
                      {formatWon(r.totalPrice)}
                    </span>
                    <span role="cell" className={styles.end}>
                      <Button
                        variant="soft"
                        size="sm"
                        style={{ padding: '0 14px', fontSize: 13 }}
                        onClick={() => setOpened(r.reservationId)}
                      >
                        상세
                      </Button>
                    </span>
                  </div>
                ))}
                {!isPending && data?.content.length === 0 && (
                  <p className={styles.empty}>
                    {tab === 'ALL' && !roomId ? '아직 들어온 예약이 없어요.' : '조건에 맞는 예약이 없어요.'}
                  </p>
                )}
              </div>
            </div>
          )}

          {!error && data && (
            <Pagination page={data.page} totalPages={data.totalPages} onChange={(next) => move(tab, roomId, next)} />
          )}
        </>
      )}

      {opened !== null && <ReservationModal key={opened} reservationId={opened} onClose={() => setOpened(null)} />}
    </main>
  )
}

// 예약 한 건의 상세(9.3)를 보여 주는 모달
function ReservationModal({ reservationId, onClose }: { reservationId: number; onClose: () => void }) {
  const { data, error } = useReservation(reservationId)
  const payment = data?.payment

  return (
    <Modal open onClose={onClose} title={`예약 ${reservationId}`} width={480} gap={16}>
      {error && (
        <Alert>
          {error instanceof ApiError ? `${error.message} (${error.status} ${error.code})` : '예약을 불러오지 못했어요.'}
        </Alert>
      )}
      {data && (
        <dl className={styles.detail}>
          <div>
            <dt>상태</dt>
            <dd>
              <Badge tone={RESERVATION_BADGE[data.status].tone}>{RESERVATION_BADGE[data.status].label}</Badge>
            </dd>
          </div>
          <div>
            <dt>객실</dt>
            <dd>
              {data.accommodation.name} · {data.room.name}
            </dd>
          </div>
          <div>
            <dt>예약자</dt>
            <dd>
              {data.guest.name} · {data.guestCount}명
            </dd>
          </div>
          <div>
            <dt>기간</dt>
            <dd>
              {formatStay(data.checkInDate, data.checkOutDate)} · {data.nights}박
            </dd>
          </div>
          <div>
            <dt>총 금액</dt>
            <dd>{formatWon(data.totalPrice)}</dd>
          </div>
          <div>
            <dt>결제</dt>
            <dd>
              {payment ? (
                <>
                  {PAYMENT_METHOD_LABEL[payment.method] ?? payment.method} · {formatWon(payment.amount)} · 포인트{' '}
                  {formatPoint(payment.usedPoint)}{' '}
                  <Badge tone={PAYMENT_BADGE[payment.status].tone} size="sm">
                    {PAYMENT_BADGE[payment.status].label}
                  </Badge>
                </>
              ) : (
                '결제 내역이 없어요'
              )}
            </dd>
          </div>
          <div>
            <dt>예약 생성</dt>
            <dd>{formatDateTime(data.createdAt)}</dd>
          </div>
          {data.cancelledAt && (
            <div>
              <dt>취소 일시</dt>
              <dd>{formatDateTime(data.cancelledAt)}</dd>
            </div>
          )}
        </dl>
      )}
      <Button variant="outline" size="lg" onClick={onClose}>
        닫기
      </Button>
    </Modal>
  )
}
