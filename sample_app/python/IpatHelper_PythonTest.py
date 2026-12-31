from IpatHelper_Python import *
import sys
import ctypes
from datetime import date

def print_bet_failure(returnValue : int):
    '''
        購入に失敗したとき、そのまま再実行してよいかを表示する
    '''

    # 直前のAPIの結果。次の通信で初期化されるため、失敗した直後に取得する
    result = ST_LAST_RESULT()
    get_last_result(result)
    for name, venue in (("中央", result.Chuou), ("地方", result.Chihou), ("海外", result.International)):
        print("  " + name + ": " + venue.ErrorCode.decode('utf-8') + " " + venue.ErrorMessage.decode('utf-8'))

    if (returnValue & RESULT_UNKNOWN) != 0:
        print("購入が成立している可能性があります。購入履歴を確認するまで再実行しないでください。")
    if (returnValue & PARTIALLY_PURCHASED) != 0:
        print("一部は購入済みです。(中央 {}件 / 地方 {}件 / 海外 {}件)".format(
            result.Chuou.BetCount, result.Chihou.BetCount, result.International.BetCount))

def main():

    # DLL が返す文字列 (馬名・レース名等) は UTF-8。既定の Windows コンソール (CP932) と
    # Python の標準出力の双方を UTF-8 に合わせないと文字化けするため、両方を切り替える。
    try:
        ctypes.windll.kernel32.SetConsoleOutputCP(65001)
        sys.stdout.reconfigure(encoding='utf-8')
    except Exception:
        pass

    try:
        # モジュールのイニシャライズ
        returnValue = init()
        if returnValue == False:
            return

        # ログイン処理(各自自分のIDに変えてください)
        returnValue = login('********', '********', '****', '****')
        if (returnValue & SUCCESS) != SUCCESS:
            if (returnValue & FAILED_OUT_OF_SERVICE) != 0:
                # 投票受付時間外またはメンテナンス中。即座に再試行しても必ず失敗する
                print("ログインに失敗しました。(サービス時間外)")
            else:
                print("ログインに失敗しました。")
            return

        # お知らせ取得。解放はラッパー内部で実施される
        notice = ST_NOTICE_DATA()
        returnValue = get_notice(notice)
        if (returnValue & SUCCESS) == SUCCESS:
            if notice.Message != "":
                print("お知らせ: " + notice.Message)
            for item in notice.ItemData:
                print("  " + item.Date + " " + item.Title + " " + item.Url)

        # オッズ取得(馬連・中央競馬/地方競馬/海外競馬に対応)。解放はラッパー内部で実施される
        oddsData = ST_ODDS_DATA()
        returnValue = get_odds(KAISAI_TOKYO, 11, SHIKIBETSU_QUINELLA, oddsData)
        if (returnValue & SUCCESS) == SUCCESS:
            print("オッズ更新時刻: " + oddsData.OddsTime + " / 明細数: " + str(oddsData.DetailCount))
            for detail in oddsData.OddsDetail:
                oddsText = "{:.1f}".format(detail.Odds / 10.0) if detail.Status == 0 else ("status=" + str(detail.Status))
                print("  " + str(detail.Horse1) + "-" + str(detail.Horse2) + " : " + oddsText)

        # 出馬表取得(中央競馬/地方競馬/海外競馬に対応)。解放はラッパー内部で実施される
        raceCard = ST_RACECARD_DATA()
        returnValue = get_race_card(KAISAI_TOKYO, 11, raceCard)
        if (returnValue & SUCCESS) == SUCCESS:
            print("レース名: " + raceCard.RaceName)
            print("締切: " + raceCard.Deadline + " / 発売状態: " + str(raceCard.RaceStatus))
            print("オッズ更新時刻: " + raceCard.OddsTime + " / 出走頭数: " + str(raceCard.EntryCount))
            for entry in raceCard.EntryData:
                name = entry.HorseName.decode('utf-8')
                sex = entry.Sex.decode('utf-8')
                jockey = entry.JockeyName.decode('utf-8')
                win = "{:.1f}".format(entry.WinOdds / 10.0) if entry.WinOddsStatus == 0 else "-"
                print("  {:2d}番 {} {}{} 斤量{:.1f} 騎手:{} 単勝:{} 人気:{}".format(
                    entry.Umaban, name, sex, entry.Age, entry.Burden / 10.0, jockey, win, entry.WinPopular))

        # 開催日。DLLは日本時間の前日〜6日後だけを受け付ける
        kaisaibi = date.today()

        # 馬券購入用のインスタンス取得
        betData = ST_BET_DATA()
        returnValue = get_bet_instance(KAISAI_NAKAYAMA, 11, kaisaibi.year, kaisaibi.month, kaisaibi.day,
                        HOUSHIKI_FORMATION, SHIKIBETSU_TRIO, 100, "1,9-2,3,13-7,3,8,10", betData)
        if (returnValue & SUCCESS) != SUCCESS:
            print("馬券購入情報の取得に失敗しました。")
            return

        # 馬券購入処理実行
        betDataList = (ST_BET_DATA * 1)()
        betDataList[0] = betData
        # 第3引数は分割送信の「間隔」(ms)。省略時は DEFAULT_WAIT_TIME
        returnValue = bet(betDataList, 1)
        if (returnValue & SUCCESS) != SUCCESS:
            print("馬券購入に失敗しました。")
            print_bet_failure(returnValue)
            return

        # 馬券購入用のインスタンス取得(WIN5)
        betDataWin5 = ST_BET_DATA_WIN5()
        returnValue = get_bet_instance_win5(100, kaisaibi.year, kaisaibi.month, kaisaibi.day, "1,14-9,13-12-2-1,1,3,5", betDataWin5)
        if (returnValue & SUCCESS) != SUCCESS:
            print("馬券購入情報(WIN5)の取得に失敗しました。")
            return

        # 馬券購入処理実行(WIN5)
        returnValue = bet_win5(betDataWin5)
        if (returnValue & SUCCESS) != SUCCESS:
            print("馬券購入(WIN5)に失敗しました。")
            print_bet_failure(returnValue)
            return
    
    finally:

        # ログアウト処理
        logout()

        # モジュールのファイナライズ
        uninit()

if __name__ == '__main__':
    main()
    
